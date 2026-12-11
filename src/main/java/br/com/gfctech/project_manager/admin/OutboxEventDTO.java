package br.com.gfctech.project_manager.admin;

import java.time.Instant;

import br.com.gfctech.project_manager.outbox.OutboxEventEntity;

public record OutboxEventDTO(String id, String aggregateType, String aggregateId, String eventType, Instant createdAt,
        Instant publishedAt, int attempts, String lastError) {

    public static OutboxEventDTO of(OutboxEventEntity e) {
        return new OutboxEventDTO(e.getId(), e.getAggregateType(), e.getAggregateId(), e.getEventType(),
                e.getCreatedAt(), e.getPublishedAt(), e.getAttempts(), e.getLastError());
    }
}
