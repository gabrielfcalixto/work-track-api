package br.com.gfctech.project_manager.billing;

import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.gfctech.project_manager.mail.EmailMessage;
import br.com.gfctech.project_manager.mail.EmailService;
import br.com.gfctech.project_manager.outbox.EventEnvelope;
import br.com.gfctech.project_manager.outbox.IdempotentConsumer;

/**
 * Reage ao NfseIssued: gera o PDF da fatura e manda pro e-mail do cliente.
 * Se o SMTP falhar, a transação volta e o Kafka entrega a mensagem de novo.
 */
@Component
public class InvoiceMailHandler {

    static final String CONSUMER = "invoice-mail";
    private static final Logger log = LoggerFactory.getLogger(InvoiceMailHandler.class);

    private final InvoiceRepository invoices;
    private final InvoicePdfGenerator pdf;
    private final EmailService email;
    private final IdempotentConsumer idempotent;
    private final TransactionTemplate tx;
    private final Clock clock;

    public InvoiceMailHandler(InvoiceRepository invoices, InvoicePdfGenerator pdf, EmailService email,
            IdempotentConsumer idempotent, TransactionTemplate tx, Clock clock) {
        this.invoices = invoices;
        this.pdf = pdf;
        this.email = email;
        this.idempotent = idempotent;
        this.tx = tx;
        this.clock = clock;
    }

    public void handle(EventEnvelope event) {
        Long invoiceId = Long.valueOf(event.aggregateId());
        tx.executeWithoutResult(status -> {
            if (!idempotent.firstTime(event.eventId(), CONSUMER)) {
                return;
            }
            InvoiceEntity invoice = invoices.findDetailedById(invoiceId).orElseThrow();
            if (invoice.getStatus() != InvoiceStatus.NFSE_EMITIDA) {
                return;
            }
            byte[] file = pdf.generate(invoice);
            try {
                email.sendNow(new EmailMessage(invoice.getClient().getEmail(),
                        "Fatura " + invoice.getReferenceMonth() + " - NFS-e " + invoice.getNfseNumber(),
                        """
                        Olá, %s!

                        Segue a fatura de %s, no valor de R$ %s.
                        NFS-e nº %s, código de verificação %s.
                        %s

                        Qualquer dúvida, é só responder este e-mail.
                        """.formatted(invoice.getClient().getName(), invoice.getReferenceMonth(),
                                invoice.getAmount(), invoice.getNfseNumber(), invoice.getNfseVerificationCode(),
                                invoice.getNfseUrl() == null ? "" : "Consulte a nota em: " + invoice.getNfseUrl()),
                        List.of(new EmailMessage.Attachment("fatura-" + invoice.getReferenceMonth() + ".pdf",
                                "application/pdf", file))));
            } catch (Exception e) {
                throw new IllegalStateException("Falha ao enviar fatura " + invoiceId + " por e-mail", e);
            }
            invoice.markSent(clock.instant());
            log.info("Fatura {} enviada para o cliente", invoiceId);
        });
    }
}
