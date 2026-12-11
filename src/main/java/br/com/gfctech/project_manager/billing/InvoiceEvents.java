package br.com.gfctech.project_manager.billing;

/** Tipos de evento da fatura que trafegam no Kafka. */
public final class InvoiceEvents {

    public static final String AGGREGATE = "INVOICE";
    public static final String CLOSED = "InvoiceClosed";
    public static final String NFSE_ISSUED = "NfseIssued";

    public record Payload(Long invoiceId, Long clientId, String referenceMonth) {}

    private InvoiceEvents() {
    }
}
