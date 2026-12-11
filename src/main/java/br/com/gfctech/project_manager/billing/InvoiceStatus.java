package br.com.gfctech.project_manager.billing;

/**
 * FECHADA -> NFSE_EMITIDA -> ENVIADA
 *        \-> NFSE_ERRO (depois de esgotar as tentativas; dá pra reprocessar)
 */
public enum InvoiceStatus {
    FECHADA,
    NFSE_EMITIDA,
    NFSE_ERRO,
    ENVIADA
}
