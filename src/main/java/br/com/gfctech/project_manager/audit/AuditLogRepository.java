package br.com.gfctech.project_manager.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {

    @Query("""
            SELECT a FROM AuditLogEntity a
            WHERE (:actor IS NULL OR a.actor = :actor)
              AND (:entity IS NULL OR a.entity = :entity)
            """)
    Page<AuditLogEntity> search(@Param("actor") String actor, @Param("entity") String entity, Pageable pageable);
}
