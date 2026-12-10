package br.com.gfctech.project_manager.nfse;

/**
 * Porta de saída pra emissão de NFS-e (Strategy). Cada prefeitura tem um padrão diferente,
 * então na prática se usa um intermediário (Focus NFe, NFE.io, eNotas...).
 * Trocar de provedor é escrever outra implementação e mudar NFSE_PROVIDER.
 */
public interface NfseGateway {

    NfseResult emitir(NfseRequest request);

    String provider();
}
