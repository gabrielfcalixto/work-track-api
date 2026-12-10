package br.com.gfctech.project_manager.nfse;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * O que é preciso pra emitir uma NFS-e de serviço. "reference" é o id da fatura:
 * o provedor usa ele como chave de idempotência, então mandar duas vezes não gera duas notas.
 */
public record NfseRequest(
        String reference,
        LocalDate issueDate,
        String tomadorDocumento,
        String tomadorRazaoSocial,
        String tomadorEmail,
        String discriminacao,
        BigDecimal valorServicos,
        BigDecimal aliquotaIss) {
}
