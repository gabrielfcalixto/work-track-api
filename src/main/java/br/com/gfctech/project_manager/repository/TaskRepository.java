package br.com.gfctech.project_manager.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.TaskStatus;

public interface TaskRepository extends JpaRepository<TaskEntity, Long> {

    @Query("SELECT t FROM TaskEntity t JOIN t.assignedUsers u WHERE u.id = :userId")
    List<TaskEntity> findByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(t) FROM TaskEntity t JOIN t.assignedUsers u WHERE u.id = :userId AND t.status = :status")
    long countByUserAndStatus(@Param("userId") Long userId, @Param("status") TaskStatus status);

    @Query("SELECT COUNT(t) FROM TaskEntity t WHERE t.project.manager = :manager")
    long countByProjectManager(@Param("manager") UserEntity manager);

    @Query("SELECT t.status, COUNT(t) FROM TaskEntity t JOIN t.assignedUsers u WHERE u.id = :userId GROUP BY t.status")
    List<Object[]> countTasksByStatus(@Param("userId") Long userId);

    boolean existsByProjectIdAndStatusNot(Long projectId, TaskStatus status);

    /**
     * Soma as horas direto no banco. Se dois lançamentos da mesma tarefa chegam juntos,
     * o "ler, somar e salvar" em Java perdia um deles (lost update). Assim não perde.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE TaskEntity t SET t.totalHours = t.totalHours + :hours WHERE t.id = :taskId")
    int addHours(@Param("taskId") Long taskId, @Param("hours") double hours);

    @Query("""
            SELECT DISTINCT t FROM TaskEntity t JOIN FETCH t.assignedUsers u JOIN FETCH t.project
            WHERE t.deadline BETWEEN :from AND :to
              AND t.status NOT IN (br.com.gfctech.project_manager.enums.TaskStatus.CONCLUIDA,
                                   br.com.gfctech.project_manager.enums.TaskStatus.CANCELADA)
            """)
    List<TaskEntity> findOpenWithDeadlineBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
