package br.com.gfctech.project_manager.jobs;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.mail.EmailMessage;
import br.com.gfctech.project_manager.mail.EmailService;
import br.com.gfctech.project_manager.repository.TaskRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Avisa por e-mail quem tem tarefa aberta vencendo nos próximos dias. */
@Component
public class DeadlineAlertJob {

    private static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TaskRepository tasks;
    private final EmailService email;
    private final Clock clock;
    private final int days;

    public DeadlineAlertJob(TaskRepository tasks, EmailService email, Clock clock, WorktrackProperties props) {
        this.tasks = tasks;
        this.email = email;
        this.clock = clock;
        this.days = props.tasks().deadlineAlertDays();
    }

    // ShedLock só trava método void, por isso o agendado chama o run()
    @Scheduled(cron = "${worktrack.tasks.deadline-alert-cron}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "alerta-prazo", lockAtMostFor = "PT10M")
    @Transactional(readOnly = true)
    public void scheduledRun() {
        run();
    }

    @Transactional(readOnly = true)
    public int run() {
        LocalDate today = LocalDate.now(clock);
        var dueSoon = tasks.findOpenWithDeadlineBetween(today, today.plusDays(days));
        int sent = 0;
        for (var task : dueSoon) {
            for (var user : task.getAssignedUsers()) {
                if (!user.isActive()) {
                    continue;
                }
                email.sendAfterCommit(EmailMessage.text(user.getEmail(), "Prazo chegando: " + task.getName(), """
                        Oi, %s!

                        A tarefa "%s" do projeto %s vence em %s e ainda está %s.
                        """.formatted(user.getName(), task.getName(), task.getProject().getName(),
                        BR.format(task.getDeadline()), task.getStatus().name().toLowerCase().replace('_', ' '))));
                sent++;
            }
        }
        return sent;
    }
}
