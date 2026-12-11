package br.com.gfctech.project_manager.outbox;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "processed_event")
@IdClass(ProcessedEventEntity.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedEventEntity {

    public record Key(String eventId, String consumer) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(length = 36)
    private String eventId;

    @Id
    private String consumer;

    @Column(nullable = false)
    private Instant processedAt;

    public ProcessedEventEntity(String eventId, String consumer, Instant processedAt) {
        this.eventId = eventId;
        this.consumer = consumer;
        this.processedAt = processedAt;
    }
}
