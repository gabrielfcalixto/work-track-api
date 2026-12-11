package br.com.gfctech.project_manager.controller;

import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.dto.DashboardDTO;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.security.UserDetailsImpl;
import br.com.gfctech.project_manager.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/dashboard")
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** Antes recebia @AuthenticationPrincipal UserEntity e sempre chegava null (o principal não é a entidade). */
    @GetMapping
    public DashboardDTO getDashboardData(@AuthenticationPrincipal UserDetailsImpl user) {
        return dashboardService.getDashboardData(user);
    }

    @GetMapping("/user-hours/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Double getUserHours(@PathVariable Long userId) {
        return dashboardService.getUserHours(userId);
    }

    @GetMapping("/user-hours-month/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Double getTotalHoursMonth(@PathVariable Long userId) {
        return dashboardService.getTotalHoursMonth(userId);
    }

    @GetMapping("/tasks/pending/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Long getPendingTasksCount(@PathVariable Long userId) {
        return dashboardService.getPendingTasksCount(userId);
    }

    @GetMapping("/tasks/completed/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Long getCompletedTasksCount(@PathVariable Long userId) {
        return dashboardService.getCompletedTasksCount(userId);
    }

    @GetMapping("/tasks/ongoing/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Long getOngoingTasksCount(@PathVariable Long userId) {
        return dashboardService.getOngoingTasksCount(userId);
    }

    @GetMapping("/tasks/distribution/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public Map<TaskStatus, Long> getTaskDistribution(@PathVariable Long userId) {
        return dashboardService.getTaskDistribution(userId);
    }

    @GetMapping("/projects/managed/{managerId}")
    @PreAuthorize("@authz.isSelfOrManager(#managerId)")
    public Long countProjectsByManager(@PathVariable Long managerId) {
        return dashboardService.countProjectsByManager(managerId);
    }
}
