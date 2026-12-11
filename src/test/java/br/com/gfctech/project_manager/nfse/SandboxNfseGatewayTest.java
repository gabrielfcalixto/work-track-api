package br.com.gfctech.project_manager.nfse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class SandboxNfseGatewayTest {

    private final SandboxNfseGateway gateway = new SandboxNfseGateway();

    @Test
    void mesmaReferenciaDevolveAMesmaNota() {
        NfseResult primeira = gateway.emitir(request("fatura-1", "Padaria"));
        NfseResult segunda = gateway.emitir(request("fatura-1", "Padaria"));

        assertThat(segunda).isEqualTo(primeira);
        assertThat(gateway.emitir(request("fatura-2", "Padaria")).number()).isNotEqualTo(primeira.number());
    }

    @Test
    void tomadorRejeitadoDaErroDefinitivo() {
        assertThatThrownBy(() -> gateway.emitir(request("f", "Empresa REJEITAR")))
                .isInstanceOf(NfseRejectedException.class);
    }

    @Test
    void tomadorInstavelFalhaDuasVezesEDepoisEmite() {
        var req = request("f-instavel", "Loja Instavel");

        assertThatThrownBy(() -> gateway.emitir(req)).isInstanceOf(NfseUnavailableException.class);
        assertThatThrownBy(() -> gateway.emitir(req)).isInstanceOf(NfseUnavailableException.class);
        assertThat(gateway.emitir(req).number()).isNotBlank();
    }

    private NfseRequest request(String ref, String tomador) {
        return new NfseRequest(ref, LocalDate.now(), "11222333000181", tomador, "a@b.com", "serviço",
                BigDecimal.TEN, new BigDecimal("0.05"));
    }
}
