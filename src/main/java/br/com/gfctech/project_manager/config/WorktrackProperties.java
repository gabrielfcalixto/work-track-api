package br.com.gfctech.project_manager.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tudo que é configurável na aplicação fica aqui, num lugar só.
 * Prefiro isso a espalhar @Value pelo código: o Spring valida no startup
 * e fica fácil de achar o que cada variável de ambiente controla.
 */
@ConfigurationProperties(prefix = "worktrack")
public record WorktrackProperties(
        Cors cors,
        Security security,
        Mail mail,
        Demo demo,
        Billing billing,
        Tasks tasks,
        Outbox outbox,
        Kafka kafka,
        Nfse nfse) {

    public record Cors(List<String> allowedOrigins) {}

    public record Security(Jwt jwt, Duration refreshTokenTtl, LoginRateLimit loginRateLimit) {
        public record Jwt(String secret, Duration accessTokenTtl) {}
        public record LoginRateLimit(int maxAttempts, Duration window) {}
    }

    public record Mail(String from) {}

    public record Demo(boolean enabled, String password) {}

    public record Billing(BigDecimal issRate, String closingCron) {}

    public record Tasks(String deadlineAlertCron, int deadlineAlertDays) {}

    public record Outbox(Duration pollInterval, int batchSize) {}

    public record Kafka(String invoiceTopic) {}

    public record Nfse(String provider, Focus focus, Prestador prestador) {
        public record Focus(String baseUrl, String token) {}
        public record Prestador(String cnpj, String inscricaoMunicipal, String codigoMunicipio, String itemListaServico) {}
    }
}
