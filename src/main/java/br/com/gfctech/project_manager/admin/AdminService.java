package br.com.gfctech.project_manager.admin;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.AuditLogRepository;
import br.com.gfctech.project_manager.billing.InvoiceRepository;
import br.com.gfctech.project_manager.config.CacheNames;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import br.com.gfctech.project_manager.outbox.OutboxEventRepository;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class AdminService {

    private final UserRepository users;
    private final ProjectRepository projects;
    private final TimeEntryRepository timeEntries;
    private final InvoiceRepository invoices;
    private final OutboxEventRepository outbox;
    private final AuditLogRepository audit;
    private final Clock clock;

    public AdminService(UserRepository users, ProjectRepository projects, TimeEntryRepository timeEntries,
            InvoiceRepository invoices, OutboxEventRepository outbox, AuditLogRepository audit, Clock clock) {
        this.users = users;
        this.projects = projects;
        this.timeEntries = timeEntries;
        this.invoices = invoices;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
    }

    @Cacheable(cacheNames = CacheNames.ADMIN_METRICS, key = "'geral'")
    public AdminMetricsDTO metrics() {
        YearMonth now = YearMonth.now(clock);
        YearMonth last = now.minusMonths(1);

        Map<String, Long> projectsByStatus = new TreeMap<>();
        for (ProjectStatus s : ProjectStatus.values()) {
            projectsByStatus.put(s.name(), projects.countByStatus(s));
        }
        Map<String, Long> invoicesByStatus = new TreeMap<>();
        for (Object[] row : invoices.countByStatus()) {
            invoicesByStatus.put(row[0].toString(), (Long) row[1]);
        }
        return new AdminMetricsDTO(
                users.countByActiveTrue(),
                users.count(),
                projectsByStatus,
                timeEntries.sumHoursBetween(now.atDay(1), now.atEndOfMonth()),
                timeEntries.sumHoursBetween(last.atDay(1), last.atEndOfMonth()),
                invoices.sumAmountByMonth(last.toString()),
                invoicesByStatus,
                outbox.countByPublishedAtIsNull());
    }

    public Page<AuditLogDTO> audit(String actor, String entity, int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "occurredAt"));
        return audit.search(blankToNull(actor), blankToNull(entity), pageable).map(AuditLogDTO::of);
    }

    public List<OutboxEventDTO> recentEvents() {
        return outbox.findTop50ByOrderByCreatedAtDesc().stream().map(OutboxEventDTO::of).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
