package br.com.gfctech.project_manager.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.outbox.OutboxPublisher;
import br.com.gfctech.project_manager.repository.ClientRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class InvoiceServiceTest {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);

    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final ClientRepository clients = mock(ClientRepository.class);
    private final TimeEntryRepository entries = mock(TimeEntryRepository.class);
    private final OutboxPublisher outbox = mock(OutboxPublisher.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);

    private InvoiceService service;
    private ClientEntity cliente;

    @BeforeEach
    void setUp() {
        var props = new WorktrackProperties(null, null, null, null,
                new WorktrackProperties.Billing(new BigDecimal("0.05"), null), null, null, null, null);
        service = new InvoiceService(invoices, clients, entries, outbox, mock(InvoicePdfGenerator.class), currentUser,
                new SimpleMeterRegistry(), clock, props);
        cliente = new ClientEntity();
        cliente.setId(7L);
        cliente.setName("Padaria");
        when(currentUser.auditName()).thenReturn("gestor");
        when(invoices.save(any())).thenAnswer(inv -> {
            InvoiceEntity i = inv.getArgument(0);
            ReflectionTestUtils.setField(i, "id", 99L);
            return i;
        });
    }

    @Test
    void fechaMesGravaFaturaEPublicaEventoNoOutbox() {
        when(clients.findById(7L)).thenReturn(Optional.of(cliente));
        when(entries.sumHoursByProjectForClient(7L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.<Object[]>of(new Object[] {1L, "App", new BigDecimal("150.00"), 10.0}));

        InvoiceDTO dto = service.close(7L, NOVEMBRO, "chave-1");

        assertThat(dto.amount()).isEqualByComparingTo("1500.00");
        assertThat(dto.closedBy()).isEqualTo("gestor");
        verify(outbox).publish(eq(InvoiceEvents.AGGREGATE), eq(99L), eq(InvoiceEvents.CLOSED),
                eq(new InvoiceEvents.Payload(99L, 7L, "2026-11")));
    }

    @Test
    void mesmaIdempotencyKeyDevolveAFaturaExistenteSemCriarOutra() {
        var existente = InvoiceEntity.close(cliente, "2026-11",
                List.of(new InvoiceItemEntity(1L, "App", BigDecimal.ONE, BigDecimal.TEN)),
                new BigDecimal("0.05"), "chave-1", "gestor", clock.instant());
        when(invoices.findByIdempotencyKey("chave-1")).thenReturn(Optional.of(existente));

        InvoiceDTO dto = service.close(7L, NOVEMBRO, "chave-1");

        assertThat(dto.referenceMonth()).isEqualTo("2026-11");
        verify(invoices, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void naoFechaDuasVezesOMesmoMes() {
        when(invoices.existsByClientIdAndReferenceMonth(7L, "2026-11")).thenReturn(true);

        assertThatThrownBy(() -> service.close(7L, NOVEMBRO, "outra-chave"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já tem fatura");
    }

    @Test
    void naoFechaMesQueNaoComecou() {
        assertThatThrownBy(() -> service.close(7L, YearMonth.of(2027, 1), null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void naoFechaSemHorasLancadas() {
        when(clients.findById(7L)).thenReturn(Optional.of(cliente));
        when(entries.sumHoursByProjectForClient(any(), any(), any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.close(7L, NOVEMBRO, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Nenhuma hora");
        verifyNoInteractions(outbox);
    }

    @Test
    void clientesPendentesIgnoraQuemJaTemFatura() {
        when(entries.findClientIdsWithHoursBetween(any(), any())).thenReturn(List.of(1L, 2L, 3L));
        when(invoices.existsByClientIdAndReferenceMonth(2L, "2026-11")).thenReturn(true);

        assertThat(service.clientsPendingClosing(NOVEMBRO)).containsExactly(1L, 3L);
    }
}
