package br.com.gfctech.project_manager.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import br.com.gfctech.project_manager.billing.InvoiceRepository;
import br.com.gfctech.project_manager.billing.InvoiceStatus;
import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

/**
 * O fluxo inteiro, de verdade: fechar o mês pela API, o evento passar pelo outbox
 * e pelo Kafka, a NFS-e ser emitida (sandbox) e o e-mail chegar com o PDF.
 */
class InvoiceFlowIT extends IntegrationTest {

    private static final YearMonth MES_PASSADO = YearMonth.now().minusMonths(1);

    @Autowired InvoiceRepository invoices;

    @Test
    void fechaMesEmiteNotaEEnviaEmailComPdf() throws Exception {
        UserEntity gestor = novoUsuario(Role.MANAGER);
        UserEntity dev = novoUsuario(Role.USER);
        ClientEntity cliente = novoCliente("Padaria Fluxo", "11222333000181");
        var tarefa = projetoComTarefa(cliente, gestor, dev, "150.00");
        lancar(dev, tarefa, MES_PASSADO.atDay(3), "09:00", "12:00");
        lancar(dev, tarefa, MES_PASSADO.atDay(4), "13:00", "15:30");

        var resposta = as(gestor.getLogin()).post().uri("/invoices/close")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(Map.of("clientId", cliente.getId(), "month", MES_PASSADO.toString()))
                .retrieve().toEntity(Map.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        Long id = ((Number) resposta.getBody().get("id")).longValue();
        assertThat(resposta.getBody().get("amount")).isEqualTo(825.0); // 5.5h x 150

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(invoices.findById(id).orElseThrow().getStatus()).isEqualTo(InvoiceStatus.ENVIADA));

        var fatura = invoices.findById(id).orElseThrow();
        assertThat(fatura.getNfseNumber()).isNotBlank();

        MimeMessage email = java.util.Arrays.stream(smtp.getReceivedMessages())
                .filter(m -> {
                    try {
                        return m.getAllRecipients()[0].toString().equals(cliente.getEmail());
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst().orElseThrow();
        assertThat(email.getSubject()).contains("NFS-e " + fatura.getNfseNumber());
        var partes = (MimeMultipart) email.getContent();
        assertThat(partes.getCount()).isEqualTo(2);
        assertThat(partes.getBodyPart(1).getFileName()).endsWith(".pdf");
    }

    @Test
    void mesmaIdempotencyKeyNaoCriaDuasFaturas() {
        UserEntity gestor = novoUsuario(Role.MANAGER);
        UserEntity dev = novoUsuario(Role.USER);
        ClientEntity cliente = novoCliente("Clinica Idem", "45723174000110");
        lancar(dev, projetoComTarefa(cliente, gestor, dev, "100.00"), MES_PASSADO.atDay(5), "09:00", "10:00");
        var api = as(gestor.getLogin());
        String chave = UUID.randomUUID().toString();

        var primeira = fechar(api, cliente.getId(), chave);
        var segunda = fechar(api, cliente.getId(), chave);
        var outraChave = api.post().uri("/invoices/close").contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(Map.of("clientId", cliente.getId(), "month", MES_PASSADO.toString()))
                .retrieve().toBodilessEntity();

        assertThat(segunda.get("id")).isEqualTo(primeira.get("id"));
        assertThat(outraChave.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void notaRecusadaFicaComErroEAdminReprocessa() {
        UserEntity admin = novoUsuario(Role.ADMIN);
        UserEntity dev = novoUsuario(Role.USER);
        ClientEntity cliente = novoCliente("Empresa REJEITAR", "19876543000103");
        lancar(dev, projetoComTarefa(cliente, admin, dev, "90.00"), MES_PASSADO.atDay(6), "09:00", "10:00");
        var api = as(admin.getLogin());

        Long id = ((Number) fechar(api, cliente.getId(), UUID.randomUUID().toString()).get("id")).longValue();

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(invoices.findById(id).orElseThrow().getStatus()).isEqualTo(InvoiceStatus.NFSE_ERRO));
        assertThat(invoices.findById(id).orElseThrow().getNfseError()).contains("E160");

        var retry = api.post().uri("/invoices/{id}/retry-nfse", id).retrieve().toEntity(Map.class);
        assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(retry.getBody().get("status")).isEqualTo("FECHADA");
    }

    @Test
    void usuarioComumNaoFatura() {
        UserEntity dev = novoUsuario(Role.USER);

        var resposta = as(dev.getLogin()).post().uri("/invoices/close").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("clientId", 1, "month", MES_PASSADO.toString()))
                .retrieve().toBodilessEntity();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fechar(org.springframework.web.client.RestClient api, Long clientId, String chave) {
        return api.post().uri("/invoices/close").contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", chave)
                .body(Map.of("clientId", clientId, "month", MES_PASSADO.toString()))
                .retrieve().body(Map.class);
    }
}
