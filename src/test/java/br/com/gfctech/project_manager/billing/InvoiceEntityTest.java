package br.com.gfctech.project_manager.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.gfctech.project_manager.entity.ClientEntity;

class InvoiceEntityTest {

    private final Instant agora = Instant.parse("2026-12-01T06:00:00Z");

    @Test
    void somaItensECalculaIssComArredondamentoBancario() {
        var itens = List.of(
                new InvoiceItemEntity(1L, "App", new BigDecimal("10.5"), new BigDecimal("150")),
                new InvoiceItemEntity(2L, "Site", new BigDecimal("3.333"), new BigDecimal("99.99")));

        var fatura = InvoiceEntity.close(new ClientEntity(), "2026-11", itens, new BigDecimal("0.05"), null, "admin", agora);

        // 10.50 x 150.00 = 1575.00 ; 3.33 x 99.99 = 332.9667 -> 332.97
        assertThat(fatura.getAmount()).isEqualByComparingTo("1907.97");
        assertThat(fatura.getTotalHours()).isEqualByComparingTo("13.83");
        // 1907.97 x 0.05 = 95.3985 -> 95.40
        assertThat(fatura.getIssAmount()).isEqualByComparingTo("95.40");
        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.FECHADA);
    }

    @Test
    void cicloDeVidaCompleto() {
        var fatura = novaFatura();

        fatura.markNfseIssued("123", "ABC", "http://nota", agora);
        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.NFSE_EMITIDA);

        fatura.markSent(agora);
        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.ENVIADA);
    }

    @Test
    void naoEnviaSemNotaEmitida() {
        var fatura = novaFatura();

        assertThatThrownBy(() -> fatura.markSent(agora)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void naoEmiteNotaDuasVezes() {
        var fatura = novaFatura();
        fatura.markNfseIssued("1", "A", null, agora);

        assertThatThrownBy(() -> fatura.markNfseIssued("2", "B", null, agora))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void erroNaNotaPodeSerReprocessado() {
        var fatura = novaFatura();
        fatura.markNfseFailed("prefeitura fora do ar");
        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.NFSE_ERRO);
        assertThat(fatura.getNfseError()).isEqualTo("prefeitura fora do ar");

        fatura.retryNfse();

        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.FECHADA);
        assertThat(fatura.getNfseError()).isNull();
    }

    @Test
    void soReprocessaQuemDeuErro() {
        assertThatThrownBy(() -> novaFatura().retryNfse()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void falhaDepoisDeEmitidaNaoMudaStatus() {
        var fatura = novaFatura();
        fatura.markNfseIssued("1", "A", null, agora);

        fatura.markNfseFailed("mensagem atrasada da DLT");

        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.NFSE_EMITIDA);
    }

    private InvoiceEntity novaFatura() {
        return InvoiceEntity.close(new ClientEntity(), "2026-11",
                List.of(new InvoiceItemEntity(1L, "App", BigDecimal.TEN, BigDecimal.TEN)),
                new BigDecimal("0.05"), null, "admin", agora);
    }
}
