package br.com.gfctech.project_manager.outbox;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, String> {

    List<OutboxEventEntity> findByPublishedAtIsNullOrderByCreatedAtAsc(Limit limit);

    List<OutboxEventEntity> findTop50ByOrderByCreatedAtDesc();

    long countByPublishedAtIsNull();
}
