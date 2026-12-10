package br.com.gfctech.project_manager.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.gfctech.project_manager.entity.TimeEntryEntity;

public interface TimeEntryRepository extends JpaRepository<TimeEntryEntity, Long> {

    @Query("SELECT te FROM TimeEntryEntity te JOIN FETCH te.taskEntity WHERE te.user.id = :userId ORDER BY te.entryDate DESC, te.startTime DESC")
    List<TimeEntryEntity> findByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(te.totalHours), 0) FROM TimeEntryEntity te WHERE te.user.id = :userId")
    Double sumHoursByUser(@Param("userId") Long userId);

    @Query("""
            SELECT COALESCE(SUM(te.totalHours), 0) FROM TimeEntryEntity te
            WHERE te.user.id = :userId AND te.entryDate BETWEEN :from AND :to
            """)
    Double sumHoursByUserBetween(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Existe outro lançamento do mesmo usuário, no mesmo dia, cruzando esse intervalo? */
    @Query("""
            SELECT COUNT(te) > 0 FROM TimeEntryEntity te
            WHERE te.user.id = :userId AND te.entryDate = :date
              AND te.startTime < :end AND te.endTime > :start
            """)
    boolean existsOverlap(@Param("userId") Long userId, @Param("date") LocalDate date,
            @Param("start") LocalTime start, @Param("end") LocalTime end);

    /**
     * Horas por projeto de um cliente num período. Vira os itens da fatura.
     * Retorna [projectId, projectName, hourlyRate, totalHours].
     */
    @Query("""
            SELECT p.id, p.name, p.hourlyRate, SUM(te.totalHours)
            FROM TimeEntryEntity te JOIN te.taskEntity t JOIN t.project p
            WHERE p.client.id = :clientId AND te.entryDate BETWEEN :from AND :to
            GROUP BY p.id, p.name, p.hourlyRate
            ORDER BY p.name
            """)
    List<Object[]> sumHoursByProjectForClient(@Param("clientId") Long clientId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT DISTINCT p.client.id FROM TimeEntryEntity te JOIN te.taskEntity t JOIN t.project p
            WHERE te.entryDate BETWEEN :from AND :to
            """)
    List<Long> findClientIdsWithHoursBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("SELECT COALESCE(SUM(te.totalHours), 0) FROM TimeEntryEntity te WHERE te.entryDate BETWEEN :from AND :to")
    Double sumHoursBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
