package br.com.gfctech.project_manager.nfse;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import tools.jackson.databind.JsonNode;

/**
 * Integração com a API de NFS-e da Focus NFe (https://focusnfe.com.br/doc/#nfse).
 *
 * A emissão lá é assíncrona: o POST devolve "processando_autorizacao" e depois
 * é preciso consultar até virar "autorizado" ou "erro_autorizacao".
 * O parâmetro ref é a chave de idempotência do lado deles.
 *
 * Os métodos ficam num bean separado do gateway porque @Retryable funciona por proxy:
 * se o gateway chamasse um método dele mesmo, o retry não rodava.
 */
@Component
@ConditionalOnProperty(name = "worktrack.nfse.provider", havingValue = "focus")
public class FocusNfeClient {

    private static final Logger log = LoggerFactory.getLogger(FocusNfeClient.class);

    private final RestClient http;
    private final WorktrackProperties.Nfse.Prestador prestador;

    public FocusNfeClient(RestClient.Builder builder, WorktrackProperties props) {
        var focus = props.nfse().focus();
        if (focus.token() == null || focus.token().isBlank()) {
            throw new IllegalStateException("FOCUS_NFE_TOKEN não configurado");
        }
        this.http = builder.baseUrl(focus.baseUrl())
                .defaultHeaders(h -> h.setBasicAuth(focus.token(), ""))
                .build();
        this.prestador = props.nfse().prestador();
    }

    @Retryable(includes = {NfseUnavailableException.class, ResourceAccessException.class},
            maxRetries = 3, delay = 1000, multiplier = 2)
    public void enviar(NfseRequest request) {
        http.post()
                .uri("/v2/nfse?ref={ref}", request.reference())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body(request))
                .retrieve()
                .onStatus(HttpStatusCode::is5xxServerError, (req, res) -> {
                    throw new NfseUnavailableException("Focus NFe respondeu " + res.getStatusCode());
                })
                .onStatus(s -> s.value() == 422, (req, res) -> {
                    // 422 com "already_processed" quer dizer que essa ref já foi enviada: segue pra consulta
                    log.info("Ref {} já enviada antes, seguindo para consulta", request.reference());
                })
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new NfseRejectedException("Focus NFe recusou o envio: " + res.getStatusCode());
                })
                .toBodilessEntity();
    }

    @Retryable(includes = NfseUnavailableException.class, maxRetries = 8, delay = 2000, multiplier = 1.5)
    public NfseResult consultar(String reference) {
        JsonNode nota = http.get().uri("/v2/nfse/{ref}", reference).retrieve().body(JsonNode.class);
        String status = nota == null ? "" : nota.path("status").asString();
        return switch (status) {
            case "autorizado" -> new NfseResult(nota.path("numero").asString(),
                    nota.path("codigo_verificacao").asString(), nota.path("url").asString());
            case "erro_autorizacao" -> throw new NfseRejectedException(nota.path("erros").toString());
            default -> throw new NfseUnavailableException("NFS-e ainda processando (status " + status + ")");
        };
    }

    private Map<String, Object> body(NfseRequest r) {
        Map<String, Object> tomador = new LinkedHashMap<>();
        tomador.put(r.tomadorDocumento().length() == 14 ? "cnpj" : "cpf", r.tomadorDocumento());
        tomador.put("razao_social", r.tomadorRazaoSocial());
        tomador.put("email", r.tomadorEmail());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("data_emissao", r.issueDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
        body.put("prestador", Map.of(
                "cnpj", prestador.cnpj(),
                "inscricao_municipal", prestador.inscricaoMunicipal(),
                "codigo_municipio", prestador.codigoMunicipio()));
        body.put("tomador", tomador);
        body.put("servico", Map.of(
                "aliquota", r.aliquotaIss().movePointRight(2),
                "discriminacao", r.discriminacao(),
                "iss_retido", false,
                "item_lista_servico", prestador.itemListaServico(),
                "valor_servicos", r.valorServicos(),
                "codigo_municipio", prestador.codigoMunicipio()));
        return body;
    }

}
