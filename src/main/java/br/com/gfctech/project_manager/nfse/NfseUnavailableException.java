package br.com.gfctech.project_manager.nfse;

/** Falha temporária (timeout, 5xx, nota ainda processando). Vale tentar de novo. */
public class NfseUnavailableException extends RuntimeException {

    public NfseUnavailableException(String message) {
        super(message);
    }

    public NfseUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
