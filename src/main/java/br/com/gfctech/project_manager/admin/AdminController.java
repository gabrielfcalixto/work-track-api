package br.com.gfctech.project_manager.admin;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.jobs.DeadlineAlertJob;
import br.com.gfctech.project_manager.jobs.MonthlyClosingJob;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Tudo aqui exige ROLE_ADMIN (regra no WebSecurityConfig para /admin/**). */
@RestController
@RequestMapping("/admin")
@Tag(name = "Painel admin")
public class AdminController {

    private final AdminService admin;
    private final MonthlyClosingJob closingJob;
    private final DeadlineAlertJob deadlineJob;
    private final Clock clock;

    public AdminController(AdminService admin, MonthlyClosingJob closingJob, DeadlineAlertJob deadlineJob, Clock clock) {
        this.admin = admin;
        this.closingJob = closingJob;
        this.deadlineJob = deadlineJob;
        this.clock = clock;
    }

    @GetMapping("/metrics")
    public AdminMetricsDTO metrics() {
        return admin.metrics();
    }

    @GetMapping("/audit")
    public PagedModel<AuditLogDTO> audit(@RequestParam(required = false) String actor,
            @RequestParam(required = false) String entity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(admin.audit(actor, entity, page, size));
    }

    @GetMapping("/events")
    @Operation(summary = "Últimos eventos do outbox", description = "Mostra o que foi (ou está esperando para ser) publicado no Kafka.")
    public List<OutboxEventDTO> events() {
        return admin.recentEvents();
    }

    @PostMapping("/jobs/monthly-closing")
    @Operation(summary = "Roda o fechamento mensal agora", description = "Sem 'month', fecha o mês anterior.")
    public Map<String, Object> runMonthlyClosing(@RequestParam(required = false) YearMonth month) {
        YearMonth target = month != null ? month : YearMonth.now(clock).minusMonths(1);
        return Map.of("month", target.toString(), "invoicesClosed", closingJob.run(target));
    }

    @PostMapping("/jobs/deadline-alerts")
    public Map<String, Object> runDeadlineAlerts() {
        return Map.of("emailsQueued", deadlineJob.run());
    }
}
