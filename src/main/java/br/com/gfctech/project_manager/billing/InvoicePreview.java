package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.util.List;

public record InvoicePreview(Long clientId, String month, List<InvoiceDTO.Item> items, BigDecimal totalHours,
        BigDecimal amount, BigDecimal issAmount, boolean alreadyClosed) {
}
