package br.com.gfctech.project_manager.outbox;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * Grava o evento na tabela outbox. Exige transação aberta (MANDATORY):
 * a ideia toda é o evento e a mudança de negócio irem pro banco juntos.
 *
 * Por que não mandar direto pro Kafka? Se eu salvo a fatura e o Kafka está fora,
 * o evento se perde. Se eu mando pro Kafka antes e o commit falha, publiquei
 * uma fatura que não existe. Com outbox os dois são uma coisa só.
 */
@Component
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public OutboxPublisher(OutboxEventRepository repository, JsonMapper jsonMapper, Clock clock) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String publish(String aggregateType, Object aggregateId, String eventType, Object payload) {
        String id = UUID.randomUUID().toString();
        repository.save(new OutboxEventEntity(id, aggregateType, String.valueOf(aggregateId), eventType,
                jsonMapper.writeValueAsString(payload), clock.instant()));
        return id;
    }
}
