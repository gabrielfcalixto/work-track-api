package br.com.gfctech.project_manager.dto;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.TaskPriority;
import br.com.gfctech.project_manager.enums.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskDTO {

    private Long id;

    @NotBlank
    private String name;

    @NotBlank
    private String description;

    @NotNull
    @PositiveOrZero
    private Double estimatedHours;

    @NotNull
    private TaskStatus status;

    @NotNull
    private TaskPriority priority;

    private Double totalHours;

    @NotNull
    private Long projectId;

    private Set<Long> assignedUserIds = new HashSet<>();

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate deadline;

    public TaskDTO(TaskEntity task) {
        this.id = task.getId();
        this.name = task.getName();
        this.description = task.getDescription();
        this.estimatedHours = task.getEstimatedHours();
        this.status = task.getStatus();
        this.priority = task.getPriority();
        this.totalHours = task.getTotalHours();
        this.projectId = task.getProject().getId();
        this.assignedUserIds = task.getAssignedUsers().stream().map(UserEntity::getId).collect(Collectors.toSet());
        this.startDate = task.getStartDate();
        this.deadline = task.getDeadline();
    }
}
