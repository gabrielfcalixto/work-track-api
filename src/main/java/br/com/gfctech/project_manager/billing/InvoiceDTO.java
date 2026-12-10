package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InvoiceDTO(
        Long id,
        Long clientId,
        String clientName,
        String referenceMonth,
        InvoiceStatus status,
        BigDecimal totalHours,
        BigDecimal amount,
        BigDecimal issRate,
        BigDecimal issAmount,
        Instant closedAt,
        String closedBy,
        String nfseNumber,
        String nfseVerificationCode,
        String nfseUrl,
        Instant nfseIssuedAt,
        String nfseError,
        Instant sentAt,
        List<Item> items) {

    public record Item(Long projectId, String projectName, BigDecimal hours, BigDecimal hourlyRate, BigDecimal amount) {}

    public static InvoiceDTO summary(InvoiceEntity i) {
        return of(i, List.of());
    }

    public static InvoiceDTO detailed(InvoiceEntity i) {
        return of(i, i.getItems().stream()
                .map(it -> new Item(it.getProjectId(), it.getProjectName(), it.getHours(), it.getHourlyRate(), it.getAmount()))
                .toList());
    }

    private static InvoiceDTO of(InvoiceEntity i, List<Item> items) {
        return new InvoiceDTO(i.getId(), i.getClient().getId(), i.getClient().getName(), i.getReferenceMonth(),
                i.getStatus(), i.getTotalHours(), i.getAmount(), i.getIssRate(), i.getIssAmount(), i.getClosedAt(),
                i.getClosedBy(), i.getNfseNumber(), i.getNfseVerificationCode(), i.getNfseUrl(), i.getNfseIssuedAt(),
                i.getNfseError(), i.getSentAt(), items);
    }
}
