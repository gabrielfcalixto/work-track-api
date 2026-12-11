package br.com.gfctech.project_manager.service;

import java.util.HashSet;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.dto.TaskDTO;
import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.exceptions.ResourceNotFoundException;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import br.com.gfctech.project_manager.security.UserDetailsImpl;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository,
            UserRepository userRepository, CurrentUser currentUser) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<TaskDTO> getAllTasks() {
        return taskRepository.findAll().stream().map(TaskDTO::new).toList();
    }

    @Transactional(readOnly = true)
    public TaskDTO getTaskById(Long id) {
        return new TaskDTO(find(id));
    }

    @Transactional(readOnly = true)
    public List<TaskDTO> getTasksByUserId(Long userId) {
        return taskRepository.findByUserId(userId).stream().map(TaskDTO::new).toList();
    }

    @Transactional
    @Audited(action = "TAREFA_CRIADA", entity = "TAREFA")
    public TaskDTO addTask(TaskDTO dto) {
        validateDates(dto);
        ProjectEntity project = projectRepository.findById(dto.getProjectId())
                .orElseThrow(() -> ResourceNotFoundException.of("Projeto", dto.getProjectId()));
        TaskEntity task = new TaskEntity();
        task.setProject(project);
        apply(dto, task);
        return new TaskDTO(taskRepository.save(task));
    }

    @Transactional
    @Audited(action = "TAREFA_ATUALIZADA", entity = "TAREFA")
    public TaskDTO updateTask(Long id, TaskDTO dto) {
        validateDates(dto);
        TaskEntity task = find(id);
        apply(dto, task);
        return new TaskDTO(task);
    }

    /**
     * Quem está na tarefa pode mudar o status dela; gestor e admin mudam qualquer uma.
     * Tarefa concluída não reabre. Quando a última tarefa fecha, o projeto fecha junto.
     */
    @Transactional
    @Audited(action = "TAREFA_STATUS", entity = "TAREFA")
    public TaskDTO updateTaskStatus(Long taskId, TaskStatus newStatus) {
        TaskEntity task = find(taskId);
        UserDetailsImpl me = currentUser.require();
        boolean assigned = task.getAssignedUsers().stream().anyMatch(u -> u.getId().equals(me.id()));
        if (!me.isManagerOrAdmin() && !assigned) {
            throw new AccessDeniedException("Só quem está na tarefa pode mudar o status.");
        }
        if (task.getStatus() == TaskStatus.CONCLUIDA && newStatus != TaskStatus.CONCLUIDA) {
            throw new BusinessException("Não é possível reabrir uma tarefa já concluída.");
        }
        task.setStatus(newStatus);
        taskRepository.flush();
        closeProjectIfDone(task.getProject());
        return new TaskDTO(task);
    }

    @Transactional
    @Audited(action = "TAREFA_ATRIBUIDA", entity = "TAREFA")
    public TaskDTO assignUserToTask(Long taskId, Long userId) {
        TaskEntity task = find(taskId);
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Usuário", userId));
        task.getAssignedUsers().add(user);
        return new TaskDTO(task);
    }

    @Transactional
    @Audited(action = "TAREFA_REMOVIDA", entity = "TAREFA")
    public void deleteTask(Long taskId) {
        TaskEntity task = find(taskId);
        if (task.getStatus() != TaskStatus.NAO_INICIADA) {
            throw new BusinessException("Não é possível excluir uma tarefa que já foi iniciada.");
        }
        task.getProject().getTasks().remove(task);
        taskRepository.delete(task);
    }

    private void apply(TaskDTO dto, TaskEntity task) {
        task.setName(dto.getName());
        task.setDescription(dto.getDescription());
        task.setEstimatedHours(dto.getEstimatedHours());
        task.setStatus(dto.getStatus());
        task.setPriority(dto.getPriority());
        task.setStartDate(dto.getStartDate());
        task.setDeadline(dto.getDeadline());
        task.setAssignedUsers(new HashSet<>(userRepository.findAllById(
                dto.getAssignedUserIds() == null ? List.of() : dto.getAssignedUserIds())));
    }

    private void closeProjectIfDone(ProjectEntity project) {
        boolean hasOpenTask = taskRepository.existsByProjectIdAndStatusNot(project.getId(), TaskStatus.CONCLUIDA);
        if (!hasOpenTask && project.getStatus() != ProjectStatus.CONCLUIDO) {
            project.setStatus(ProjectStatus.CONCLUIDO);
        }
    }

    private void validateDates(TaskDTO dto) {
        if (dto.getStartDate().isAfter(dto.getDeadline())) {
            throw new IllegalArgumentException("A data de início não pode ser depois do prazo.");
        }
    }

    private TaskEntity find(Long id) {
        return taskRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("Tarefa", id));
    }
}
