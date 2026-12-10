package br.com.gfctech.project_manager.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDTO {

    private Long id;

    @NotBlank
    private String name;

    @NotBlank
    private String description;

    @NotNull
    @PositiveOrZero
    private Float hours;

    @NotNull
    private ProjectStatus status;

    @NotNull
    private Long managerId;

    @NotNull
    private Long clientId;

    private Set<Long> teamMemberIds = new HashSet<>();

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate deadline;

    /** Valor da hora cobrada do cliente nesse projeto. Base do faturamento. */
    @DecimalMin(value = "0.00")
    private BigDecimal hourlyRate;

    public ProjectDTO(ProjectEntity project) {
        this.id = project.getId();
        this.name = project.getName();
        this.description = project.getDescription();
        this.hours = project.getHours();
        this.status = project.getStatus();
        this.managerId = project.getManager() != null ? project.getManager().getId() : null;
        this.clientId = project.getClient() != null ? project.getClient().getId() : null;
        this.teamMemberIds = project.getTeamMembers().stream().map(UserEntity::getId).collect(Collectors.toSet());
        this.startDate = project.getStartDate();
        this.deadline = project.getDeadline();
        this.hourlyRate = project.getHourlyRate();
    }
}
