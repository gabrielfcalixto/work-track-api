package br.com.gfctech.project_manager.billing;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import br.com.gfctech.project_manager.outbox.EventEnvelope;
import tools.jackson.databind.json.JsonMapper;

/**
 * Porta de entrada dos eventos de fatura vindos do Kafka.
 * Retry com backoff e DLT ficam no KafkaConfig.
 */
@Component
public class InvoiceEventsListener {

    private static final Logger log = LoggerFactory.getLogger(InvoiceEventsListener.class);

    private final NfseEmissionHandler nfse;
    private final InvoiceMailHandler mail;
    private final JsonMapper json;

    public InvoiceEventsListener(NfseEmissionHandler nfse, InvoiceMailHandler mail, JsonMapper json) {
        this.nfse = nfse;
        this.mail = mail;
        this.json = json;
    }

    @KafkaListener(topics = "${worktrack.kafka.invoice-topic}", groupId = "work-track-invoices")
    public void onMessage(ConsumerRecord<String, String> record) {
        EventEnvelope event = json.readValue(record.value(), EventEnvelope.class);
        switch (event.type()) {
            case InvoiceEvents.CLOSED -> nfse.handle(event);
            case InvoiceEvents.NFSE_ISSUED -> mail.handle(event);
            default -> log.debug("Evento {} ignorado", event.type());
        }
    }

    /**
     * Mensagens que esgotaram as tentativas caem aqui. Se era emissão de NFS-e,
     * a fatura vira NFSE_ERRO e aparece no painel admin com botão de reprocessar.
     */
    @KafkaListener(topics = "${worktrack.kafka.invoice-topic}-dlt", groupId = "work-track-invoices-dlt")
    public void onDeadLetter(ConsumerRecord<String, String> record,
            @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) String error) {
        EventEnvelope event = json.readValue(record.value(), EventEnvelope.class);
        log.error("Evento {} ({}) foi para a DLT: {}", event.eventId(), event.type(), error);
        if (InvoiceEvents.CLOSED.equals(event.type())) {
            nfse.markFailed(Long.valueOf(event.aggregateId()), error == null ? "Falha após várias tentativas" : error);
        }
    }
}
