package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<InvoiceEntity, Long> {

    Optional<InvoiceEntity> findByIdempotencyKey(String idempotencyKey);

    boolean existsByClientIdAndReferenceMonth(Long clientId, String referenceMonth);

    @EntityGraph(attributePaths = {"client", "items"})
    @Query("SELECT i FROM InvoiceEntity i WHERE i.id = :id")
    Optional<InvoiceEntity> findDetailedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"client"})
    @Query("""
            SELECT i FROM InvoiceEntity i
            WHERE (:status IS NULL OR i.status = :status)
              AND (:month IS NULL OR i.referenceMonth = :month)
            ORDER BY i.referenceMonth DESC, i.id DESC
            """)
    List<InvoiceEntity> search(@Param("status") InvoiceStatus status, @Param("month") String month);

    @Query("SELECT i.status, COUNT(i) FROM InvoiceEntity i GROUP BY i.status")
    List<Object[]> countByStatus();

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM InvoiceEntity i WHERE i.referenceMonth = :month")
    BigDecimal sumAmountByMonth(@Param("month") String month);
}
