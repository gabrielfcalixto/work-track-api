package br.com.gfctech.project_manager.billing;

import java.time.Clock;
import java.time.LocalDate;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.gfctech.project_manager.nfse.NfseGateway;
import br.com.gfctech.project_manager.nfse.NfseRejectedException;
import br.com.gfctech.project_manager.nfse.NfseRequest;
import br.com.gfctech.project_manager.nfse.NfseResult;
import br.com.gfctech.project_manager.outbox.EventEnvelope;
import br.com.gfctech.project_manager.outbox.IdempotentConsumer;
import br.com.gfctech.project_manager.outbox.OutboxPublisher;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Reage ao InvoiceClosed emitindo a NFS-e.
 *
 * A chamada ao provedor fica fora de transação de propósito: não faz sentido
 * segurar conexão do banco enquanto espera a prefeitura responder.
 * A transação só abre pra ler a fatura e depois pra gravar o resultado.
 */
@Component
public class NfseEmissionHandler {

    static final String CONSUMER = "nfse-emission";
    private static final Logger log = LoggerFactory.getLogger(NfseEmissionHandler.class);

    private final InvoiceRepository invoices;
    private final NfseGateway gateway;
    private final IdempotentConsumer idempotent;
    private final OutboxPublisher outbox;
    private final TransactionTemplate tx;
    private final MeterRegistry meters;
    private final Clock clock;

    public NfseEmissionHandler(InvoiceRepository invoices, NfseGateway gateway, IdempotentConsumer idempotent,
            OutboxPublisher outbox, TransactionTemplate tx, MeterRegistry meters, Clock clock) {
        this.invoices = invoices;
        this.gateway = gateway;
        this.idempotent = idempotent;
        this.outbox = outbox;
        this.tx = tx;
        this.meters = meters;
        this.clock = clock;
    }

    public void handle(EventEnvelope event) {
        Long invoiceId = Long.valueOf(event.aggregateId());
        NfseRequest request = tx.execute(status -> invoices.findDetailedById(invoiceId)
                .filter(InvoiceEntity::awaitingNfse)
                .map(this::toRequest)
                .orElse(null));
        if (request == null) {
            log.info("Fatura {} não está aguardando NFS-e, ignorando evento {}", invoiceId, event.eventId());
            return;
        }

        NfseResult result;
        try {
            result = Timer.builder("worktrack.nfse.emission")
                    .tag("provider", gateway.provider())
                    .register(meters)
                    .recordCallable(() -> gateway.emitir(request));
        } catch (NfseRejectedException e) {
            // erro de dado: tentar de novo não resolve, marca e para aqui
            log.warn("NFS-e da fatura {} recusada: {}", invoiceId, e.getMessage());
            markFailed(invoiceId, e.getMessage());
            return;
        } catch (RuntimeException e) {
            throw e; // temporário: o error handler do Kafka tenta de novo e, no fim, manda pra DLT
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }

        tx.executeWithoutResult(status -> {
            if (!idempotent.firstTime(event.eventId(), CONSUMER)) {
                return;
            }
            InvoiceEntity invoice = invoices.findById(invoiceId).orElseThrow();
            if (!invoice.awaitingNfse()) {
                return;
            }
            invoice.markNfseIssued(result.number(), result.verificationCode(), result.url(), clock.instant());
            outbox.publish(InvoiceEvents.AGGREGATE, invoiceId, InvoiceEvents.NFSE_ISSUED,
                    new InvoiceEvents.Payload(invoiceId, invoice.getClient().getId(), invoice.getReferenceMonth()));
        });
        meters.counter("worktrack.nfse.issued", "provider", gateway.provider()).increment();
        log.info("NFS-e {} emitida para a fatura {}", result.number(), invoiceId);
    }

    public void markFailed(Long invoiceId, String error) {
        tx.executeWithoutResult(status -> invoices.findById(invoiceId).ifPresent(i -> i.markNfseFailed(error)));
        meters.counter("worktrack.nfse.failed", "provider", gateway.provider()).increment();
    }

    private NfseRequest toRequest(InvoiceEntity invoice) {
        var client = invoice.getClient();
        String discriminacao = "Serviços de desenvolvimento de software - competência " + invoice.getReferenceMonth()
                + "\n" + invoice.getItems().stream()
                        .map(i -> "%s: %s h x R$ %s".formatted(i.getProjectName(), i.getHours(), i.getHourlyRate()))
                        .collect(Collectors.joining("\n"));
        String nome = client.getRazaoSocial() != null && !client.getRazaoSocial().isBlank()
                ? client.getRazaoSocial() : client.getName();
        return new NfseRequest("worktrack-fatura-" + invoice.getId(), LocalDate.now(clock), client.documento(), nome,
                client.getEmail(), discriminacao, invoice.getAmount(), invoice.getIssRate());
    }
}
