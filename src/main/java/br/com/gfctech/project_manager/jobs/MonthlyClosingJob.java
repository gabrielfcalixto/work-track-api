package br.com.gfctech.project_manager.jobs;

import java.time.Clock;
import java.time.YearMonth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.gfctech.project_manager.billing.InvoiceService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Todo dia 1º, de madrugada, fecha o mês anterior de todo cliente que teve hora lançada.
 * Pode ser disparado na mão pelo painel admin também.
 */
@Component
public class MonthlyClosingJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyClosingJob.class);

    private final InvoiceService invoices;
    private final Clock clock;

    public MonthlyClosingJob(InvoiceService invoices, Clock clock) {
        this.invoices = invoices;
        this.clock = clock;
    }

    @Scheduled(cron = "${worktrack.billing.closing-cron}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "fechamento-mensal", lockAtMostFor = "PT30M")
    public void closePreviousMonth() {
        run(YearMonth.now(clock).minusMonths(1));
    }

    public int run(YearMonth month) {
        int closed = 0;
        for (Long clientId : invoices.clientsPendingClosing(month)) {
            try {
                // cada fechamento na sua transação: um cliente com problema não trava os outros
                invoices.close(clientId, month, "job-" + month + "-" + clientId);
                closed++;
            } catch (Exception e) {
                log.error("Não consegui fechar a fatura do cliente {} em {}", clientId, month, e);
            }
        }
        log.info("Fechamento de {}: {} fatura(s) criada(s)", month, closed);
        return closed;
    }
}
