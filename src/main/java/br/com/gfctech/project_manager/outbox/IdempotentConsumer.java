package br.com.gfctech.project_manager.outbox;

import java.time.Clock;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra que um evento foi processado por um consumidor, na mesma transação
 * do efeito no banco. Se a mensagem chegar de novo, existsById devolve true e
 * o consumidor ignora.
 *
 * Duas entregas simultâneas da mesma mensagem? A PK (event_id, consumer)
 * faz a segunda transação falhar no commit, então só uma vinga.
 */
@Component
public class IdempotentConsumer {

    private final ProcessedEventRepository repository;
    private final Clock clock;

    public IdempotentConsumer(ProcessedEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(String eventId, String consumer) {
        if (repository.existsById(new ProcessedEventEntity.Key(eventId, consumer))) {
            return false;
        }
        repository.saveAndFlush(new ProcessedEventEntity(eventId, consumer, clock.instant()));
        return true;
    }
}
