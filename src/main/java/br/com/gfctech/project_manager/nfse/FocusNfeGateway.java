package br.com.gfctech.project_manager.nfse;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Component;

/**
 * Emissão pela Focus NFe. Resiliência com o que veio no Spring Framework 7:
 * - @Retryable com backoff exponencial nas falhas temporárias (no FocusNfeClient);
 * - @ConcurrencyLimit pra não abrir chamada demais contra o provedor ao mesmo tempo.
 */
@Component
@ConditionalOnProperty(name = "worktrack.nfse.provider", havingValue = "focus")
public class FocusNfeGateway implements NfseGateway {

    private final FocusNfeClient client;

    public FocusNfeGateway(FocusNfeClient client) {
        this.client = client;
    }

    @Override
    @ConcurrencyLimit(5)
    public NfseResult emitir(NfseRequest request) {
        client.enviar(request);
        return client.consultar(request.reference());
    }

    @Override
    public String provider() {
        return "focus";
    }
}
