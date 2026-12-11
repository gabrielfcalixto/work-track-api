package br.com.gfctech.project_manager.admin;

import java.time.Instant;

import br.com.gfctech.project_manager.audit.AuditLogEntity;

public record AuditLogDTO(Long id, Instant occurredAt, String actor, String action, String entity, String entityId,
        String requestId) {

    public static AuditLogDTO of(AuditLogEntity a) {
        return new AuditLogDTO(a.getId(), a.getOccurredAt(), a.getActor(), a.getAction(), a.getEntity(),
                a.getEntityId(), a.getRequestId());
    }
}
