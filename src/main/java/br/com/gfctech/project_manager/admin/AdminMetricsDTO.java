package br.com.gfctech.project_manager.admin;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

public record AdminMetricsDTO(
        long activeUsers,
        long totalUsers,
        Map<String, Long> projectsByStatus,
        double hoursThisMonth,
        double hoursLastMonth,
        BigDecimal billedLastMonth,
        Map<String, Long> invoicesByStatus,
        long outboxPending) implements Serializable {
}
