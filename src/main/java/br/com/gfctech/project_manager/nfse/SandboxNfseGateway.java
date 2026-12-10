package br.com.gfctech.project_manager.nfse;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Provedor de mentira pra rodar local e nos testes, sem conta em provedor nenhum.
 *
 * Imita o comportamento que importa de um provedor real:
 * - mesma referência devolve a mesma nota (idempotente);
 * - tomador com "REJEITAR" no nome é recusado (erro definitivo);
 * - tomador com "INSTAVEL" no nome falha nas duas primeiras tentativas (erro temporário).
 * Assim dá pra ver o retry e a DLT funcionando na demo.
 */
@Component
@ConditionalOnProperty(name = "worktrack.nfse.provider", havingValue = "sandbox", matchIfMissing = true)
public class SandboxNfseGateway implements NfseGateway {

    private static final Logger log = LoggerFactory.getLogger(SandboxNfseGateway.class);

    private final AtomicLong sequence = new AtomicLong(1000);
    private final Map<String, NfseResult> issued = new ConcurrentHashMap<>();
    private final Map<String, Integer> attempts = new ConcurrentHashMap<>();

    @Override
    public NfseResult emitir(NfseRequest request) {
        String tomador = request.tomadorRazaoSocial().toUpperCase(Locale.ROOT);
        if (tomador.contains("REJEITAR")) {
            throw new NfseRejectedException("E160 - Tomador com cadastro irregular na prefeitura (sandbox)");
        }
        if (tomador.contains("INSTAVEL") && attempts.merge(request.reference(), 1, Integer::sum) <= 2) {
            throw new NfseUnavailableException("Webservice da prefeitura fora do ar (sandbox)");
        }
        return issued.computeIfAbsent(request.reference(), ref -> {
            String number = String.valueOf(sequence.incrementAndGet());
            String code = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            log.info("NFS-e sandbox {} emitida para a fatura {}", number, ref);
            return new NfseResult(number, code, "https://sandbox.worktrack.local/nfse/" + number);
        });
    }

    @Override
    public String provider() {
        return "sandbox";
    }
}
