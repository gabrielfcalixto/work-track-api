package br.com.gfctech.project_manager.billing;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CloseInvoiceRequest(
        @NotNull Long clientId,
        @NotNull @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "use o formato AAAA-MM") String month) {
}
