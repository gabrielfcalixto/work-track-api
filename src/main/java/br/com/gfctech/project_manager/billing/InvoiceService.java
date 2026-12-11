package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.config.CacheNames;
import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.exceptions.ResourceNotFoundException;
import br.com.gfctech.project_manager.outbox.OutboxPublisher;
import br.com.gfctech.project_manager.repository.ClientRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoiceRepository;
    private final ClientRepository clientRepository;
    private final TimeEntryRepository timeEntryRepository;
    private final OutboxPublisher outbox;
    private final InvoicePdfGenerator pdfGenerator;
    private final CurrentUser currentUser;
    private final MeterRegistry meters;
    private final Clock clock;
    private final BigDecimal issRate;

    public InvoiceService(InvoiceRepository invoiceRepository, ClientRepository clientRepository,
            TimeEntryRepository timeEntryRepository, OutboxPublisher outbox, InvoicePdfGenerator pdfGenerator,
            CurrentUser currentUser,
            MeterRegistry meters, Clock clock, WorktrackProperties props) {
        this.invoiceRepository = invoiceRepository;
        this.clientRepository = clientRepository;
        this.timeEntryRepository = timeEntryRepository;
        this.outbox = outbox;
        this.pdfGenerator = pdfGenerator;
        this.currentUser = currentUser;
        this.meters = meters;
        this.clock = clock;
        this.issRate = props.billing().issRate();
    }

    /** Mostra como a fatura vai ficar, sem gravar nada. */
    @Transactional(readOnly = true)
    public InvoicePreview preview(Long clientId, YearMonth month) {
        List<InvoiceItemEntity> items = computeItems(clientId, month);
        BigDecimal hours = items.stream().map(InvoiceItemEntity::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal amount = items.stream().map(InvoiceItemEntity::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new InvoicePreview(clientId, month.toString(),
                items.stream().map(i -> new InvoiceDTO.Item(i.getProjectId(), i.getProjectName(), i.getHours(),
                        i.getHourlyRate(), i.getAmount())).toList(),
                hours, amount, Money.round(amount.multiply(issRate)),
                invoiceRepository.existsByClientIdAndReferenceMonth(clientId, month.toString()));
    }

    /**
     * Fecha o mês de um cliente: soma as horas por projeto, grava a fatura e,
     * na mesma transação, o evento InvoiceClosed no outbox.
     *
     * Idempotência: se o front reenviar a mesma requisição (duplo clique, retry de rede)
     * com o mesmo Idempotency-Key, devolve a fatura já criada em vez de dar erro.
     * E a unique (cliente, mês) no banco segura o caso de duas chaves diferentes.
     */
    @Transactional
    @Audited(action = "FATURA_FECHADA", entity = "FATURA")
    @CacheEvict(cacheNames = CacheNames.ADMIN_METRICS, allEntries = true)
    public InvoiceDTO close(Long clientId, YearMonth month, String idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = invoiceRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return InvoiceDTO.detailed(existing.get());
            }
        }
        if (!month.isBefore(YearMonth.now(clock).plusMonths(1))) {
            throw new BusinessException("Não dá pra fechar um mês que ainda não começou.");
        }
        if (invoiceRepository.existsByClientIdAndReferenceMonth(clientId, month.toString())) {
            throw new BusinessException("Esse cliente já tem fatura fechada em " + month + ".");
        }
        ClientEntity client = clientRepository.findById(clientId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cliente", clientId));
        List<InvoiceItemEntity> items = computeItems(clientId, month);
        if (items.isEmpty()) {
            throw new BusinessException("Nenhuma hora lançada para esse cliente em " + month + ".");
        }

        InvoiceEntity invoice = invoiceRepository.save(InvoiceEntity.close(client, month.toString(), items, issRate,
                idempotencyKey, currentUser.auditName(), clock.instant()));
        outbox.publish(InvoiceEvents.AGGREGATE, invoice.getId(), InvoiceEvents.CLOSED,
                new InvoiceEvents.Payload(invoice.getId(), clientId, month.toString()));

        meters.counter("worktrack.invoices.closed").increment();
        log.info("Fatura {} fechada: cliente {} mês {} valor {}", invoice.getId(), clientId, month, invoice.getAmount());
        return InvoiceDTO.detailed(invoice);
    }

    /** Clientes com horas no mês e ainda sem fatura. Usado pelo job de fechamento. */
    @Transactional(readOnly = true)
    public List<Long> clientsPendingClosing(YearMonth month) {
        return timeEntryRepository.findClientIdsWithHoursBetween(month.atDay(1), month.atEndOfMonth()).stream()
                .filter(id -> !invoiceRepository.existsByClientIdAndReferenceMonth(id, month.toString()))
                .toList();
    }

    /** Fatura com erro na NFS-e volta pra fila: novo evento InvoiceClosed pelo outbox. */
    @Transactional
    @Audited(action = "NFSE_REPROCESSADA", entity = "FATURA")
    public InvoiceDTO retryNfse(Long invoiceId) {
        InvoiceEntity invoice = find(invoiceId);
        invoice.retryNfse();
        outbox.publish(InvoiceEvents.AGGREGATE, invoice.getId(), InvoiceEvents.CLOSED,
                new InvoiceEvents.Payload(invoice.getId(), invoice.getClient().getId(), invoice.getReferenceMonth()));
        return InvoiceDTO.summary(invoice);
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> search(InvoiceStatus status, String month) {
        return invoiceRepository.search(status, month).stream().map(InvoiceDTO::summary).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceDTO get(Long id) {
        return InvoiceDTO.detailed(find(id));
    }

    public record PdfFile(String filename, byte[] content) {}

    @Transactional(readOnly = true)
    public PdfFile pdf(Long id) {
        InvoiceEntity invoice = find(id);
        return new PdfFile("fatura-" + invoice.getId() + "-" + invoice.getReferenceMonth() + ".pdf",
                pdfGenerator.generate(invoice));
    }

    private InvoiceEntity find(Long id) {
        return invoiceRepository.findDetailedById(id).orElseThrow(() -> ResourceNotFoundException.of("Fatura", id));
    }

    private List<InvoiceItemEntity> computeItems(Long clientId, YearMonth month) {
        return timeEntryRepository.sumHoursByProjectForClient(clientId, month.atDay(1), month.atEndOfMonth())
                .stream()
                .map(row -> new InvoiceItemEntity((Long) row[0], (String) row[1],
                        BigDecimal.valueOf(((Number) row[3]).doubleValue()), (BigDecimal) row[2]))
                .toList();
    }
}
