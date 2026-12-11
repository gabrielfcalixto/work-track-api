package br.com.gfctech.project_manager.outbox;

import java.time.Instant;

import tools.jackson.databind.JsonNode;

/**
 * Formato de toda mensagem que vai pro Kafka. O eventId é o que o consumidor usa
 * pra saber se já processou aquela mensagem.
 */
public record EventEnvelope(String eventId, String type, String aggregateId, Instant occurredAt, JsonNode payload) {
}
