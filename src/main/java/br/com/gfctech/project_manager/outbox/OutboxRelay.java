package br.com.gfctech.project_manager.outbox;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lê o outbox e publica no Kafka.
 *
 * - Roda com ShedLock: com várias instâncias, só uma publica por vez, e a ordem
 *   dos eventos de uma mesma fatura é mantida.
 * - A chave da mensagem é o id da fatura, então todos os eventos dela caem na
 *   mesma partição e são consumidos em ordem.
 * - Se cair depois de publicar e antes de marcar como publicado, o evento sai
 *   de novo. Isso é esperado (at-least-once); o consumidor é idempotente.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final String topic;
    private final int batchSize;

    public OutboxRelay(OutboxEventRepository repository, KafkaTemplate<String, String> kafka, JsonMapper jsonMapper,
            Clock clock, WorktrackProperties props) {
        this.repository = repository;
        this.kafka = kafka;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.topic = props.kafka().invoiceTopic();
        this.batchSize = props.outbox().batchSize();
    }

    @Scheduled(fixedDelayString = "${worktrack.outbox.poll-interval}")
    @SchedulerLock(name = "outbox-relay", lockAtMostFor = "PT1M")
    @Transactional
    public void relay() {
        List<OutboxEventEntity> pending = repository.findByPublishedAtIsNullOrderByCreatedAtAsc(Limit.of(batchSize));
        for (OutboxEventEntity event : pending) {
            try {
                EventEnvelope envelope = new EventEnvelope(event.getId(), event.getEventType(), event.getAggregateId(),
                        event.getCreatedAt(), jsonMapper.readTree(event.getPayload()));
                kafka.send(topic, event.getAggregateId(), jsonMapper.writeValueAsString(envelope))
                        .get(10, TimeUnit.SECONDS);
                event.markPublished(clock.instant());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                // para no primeiro erro pra não publicar eventos fora de ordem
                log.warn("Falha ao publicar evento {} ({}): {}", event.getId(), event.getEventType(), e.getMessage());
                event.markFailed(e.getMessage());
                return;
            }
        }
    }
}
