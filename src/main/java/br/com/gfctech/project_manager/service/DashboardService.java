package br.com.gfctech.project_manager.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.config.CacheNames;
import br.com.gfctech.project_manager.dto.DashboardDTO;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.UserDetailsImpl;

/**
 * Os números do dashboard são consultas de agregação que o front chama a cada tela aberta.
 * Ficam em cache no Redis por 5 minutos e o cache é limpo quando alguém lança horas.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final TimeEntryRepository timeEntryRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public DashboardService(ProjectRepository projectRepository, TaskRepository taskRepository,
            TimeEntryRepository timeEntryRepository, UserRepository userRepository, Clock clock) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.timeEntryRepository = timeEntryRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Cacheable(cacheNames = CacheNames.DASHBOARD, key = "'resumo:' + #user.id()")
    public DashboardDTO getDashboardData(UserDetailsImpl user) {
        DashboardDTO dashboard = new DashboardDTO();
        switch (user.role()) {
            case USER -> {
                dashboard.setTotalHoursWorked(timeEntryRepository.sumHoursByUser(user.id()));
                dashboard.setTasksInProgress(taskRepository.countByUserAndStatus(user.id(), TaskStatus.EM_ANDAMENTO));
            }
            case MANAGER -> {
                var manager = userRepository.getReferenceById(user.id());
                dashboard.setProjectsManaged(projectRepository.countByManager(manager));
                dashboard.setTasksCreated(taskRepository.countByProjectManager(manager));
            }
            case ADMIN -> {
                dashboard.setTotalUsers(userRepository.count());
                dashboard.setTotalProjects(projectRepository.count());
                dashboard.setTotalTasks(taskRepository.count());
            }
        }
        return dashboard;
    }

    @Cacheable(cacheNames = CacheNames.DASHBOARD, key = "'horas:' + #userId")
    public Double getUserHours(Long userId) {
        return timeEntryRepository.sumHoursByUser(userId);
    }

    @Cacheable(cacheNames = CacheNames.DASHBOARD, key = "'horas-mes:' + #userId")
    public Double getTotalHoursMonth(Long userId) {
        YearMonth month = YearMonth.now(clock);
        LocalDate from = month.atDay(1);
        return timeEntryRepository.sumHoursByUserBetween(userId, from, month.atEndOfMonth());
    }

    public Long getPendingTasksCount(Long userId) {
        return taskRepository.countByUserAndStatus(userId, TaskStatus.NAO_INICIADA);
    }

    /** Antes comparava com 'COMPLETA', que não existe no enum, e sempre dava zero. */
    public Long getCompletedTasksCount(Long userId) {
        return taskRepository.countByUserAndStatus(userId, TaskStatus.CONCLUIDA);
    }

    public Long getOngoingTasksCount(Long userId) {
        return taskRepository.countByUserAndStatus(userId, TaskStatus.EM_ANDAMENTO);
    }

    public Long countProjectsByManager(Long managerId) {
        return projectRepository.countByManagerId(managerId);
    }

    public Map<TaskStatus, Long> getTaskDistribution(Long userId) {
        Map<TaskStatus, Long> distribution = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            distribution.put(status, 0L);
        }
        for (Object[] row : taskRepository.countTasksByStatus(userId)) {
            distribution.put((TaskStatus) row[0], (Long) row[1]);
        }
        return distribution;
    }
}
