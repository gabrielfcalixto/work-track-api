package br.com.gfctech.project_manager.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import br.com.gfctech.project_manager.entity.ClientEntity;

class InvoicePdfGeneratorTest {

    @Test
    void geraPdfComItensTotaisENumeroDaNota() throws Exception {
        var cliente = new ClientEntity();
        cliente.setName("Padaria");
        cliente.setRazaoSocial("Padaria Pão Quente Ltda");
        cliente.setCnpj("11222333000181");
        cliente.setEmail("fin@padaria.local");
        var fatura = InvoiceEntity.close(cliente, "2026-11",
                List.of(new InvoiceItemEntity(1L, "App de delivery", new BigDecimal("10"), new BigDecimal("150"))),
                new BigDecimal("0.05"), null, "admin", Instant.parse("2026-12-01T10:00:00Z"));
        fatura.markNfseIssued("4321", "XYZ99", null, Instant.parse("2026-12-01T10:05:00Z"));

        byte[] pdf = new InvoicePdfGenerator().generate(fatura);

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        try (PdfReader reader = new PdfReader(pdf)) {
            String texto = new PdfTextExtractor(reader).getTextFromPage(1);
            assertThat(texto)
                    .contains("Padaria Pão Quente Ltda")
                    .contains("App de delivery")
                    .contains("1.500,00")
                    .contains("NFS-e nº 4321");
        }
    }
}
