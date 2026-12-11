package br.com.gfctech.project_manager.nfse;

/** A prefeitura/provedor recusou a nota. Não adianta tentar de novo sem corrigir os dados. */
public class NfseRejectedException extends RuntimeException {

    public NfseRejectedException(String message) {
        super(message);
    }
}
