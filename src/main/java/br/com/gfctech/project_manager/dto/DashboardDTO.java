package br.com.gfctech.project_manager.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class DashboardDTO implements Serializable {

    private Double totalHoursWorked;
    private Long tasksInProgress;
    private Long projectsManaged;
    private Long tasksCreated;
    private Long usersManaged;
    private Long totalUsers;
    private Long totalProjects;
    private Long totalTasks;
}
