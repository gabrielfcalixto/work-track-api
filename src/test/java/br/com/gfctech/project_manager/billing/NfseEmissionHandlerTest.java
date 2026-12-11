package br.com.gfctech.project_manager.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.nfse.NfseGateway;
import br.com.gfctech.project_manager.nfse.NfseRejectedException;
import br.com.gfctech.project_manager.nfse.NfseResult;
import br.com.gfctech.project_manager.nfse.NfseUnavailableException;
import br.com.gfctech.project_manager.outbox.EventEnvelope;
import br.com.gfctech.project_manager.outbox.IdempotentConsumer;
import br.com.gfctech.project_manager.outbox.OutboxPublisher;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class NfseEmissionHandlerTest {

    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final NfseGateway gateway = mock(NfseGateway.class);
    private final IdempotentConsumer idempotent = mock(IdempotentConsumer.class);
    private final OutboxPublisher outbox = mock(OutboxPublisher.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private NfseEmissionHandler handler;
    private InvoiceEntity fatura;
    private final EventEnvelope evento = new EventEnvelope("ev-1", InvoiceEvents.CLOSED, "5", Instant.now(), null);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // TransactionTemplate "de mentira" que só executa o callback
        when(tx.execute(any())).thenAnswer(inv ->
                ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(new SimpleTransactionStatus()));
        org.mockito.Mockito.doAnswer(inv -> {
            ((java.util.function.Consumer<Object>) inv.getArgument(0)).accept(new SimpleTransactionStatus());
            return null;
        }).when(tx).executeWithoutResult(any());

        handler = new NfseEmissionHandler(invoices, gateway, idempotent, outbox, tx, new SimpleMeterRegistry(),
                Clock.systemUTC());
        var cliente = new ClientEntity();
        cliente.setId(1L);
        cliente.setName("Padaria");
        cliente.setCnpj("11222333000181");
        cliente.setEmail("p@x.com");
        fatura = InvoiceEntity.close(cliente, "2026-11",
                List.of(new InvoiceItemEntity(1L, "App", BigDecimal.TEN, BigDecimal.TEN)),
                new BigDecimal("0.05"), null, "admin", Instant.now());
        when(invoices.findDetailedById(5L)).thenReturn(Optional.of(fatura));
        when(invoices.findById(5L)).thenReturn(Optional.of(fatura));
        when(gateway.provider()).thenReturn("teste");
    }

    @Test
    void emiteNotaEPublicaNfseIssued() {
        when(gateway.emitir(any())).thenReturn(new NfseResult("777", "COD", null));
        when(idempotent.firstTime("ev-1", NfseEmissionHandler.CONSUMER)).thenReturn(true);

        handler.handle(evento);

        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.NFSE_EMITIDA);
        assertThat(fatura.getNfseNumber()).isEqualTo("777");
        verify(outbox).publish(InvoiceEvents.AGGREGATE, 5L, InvoiceEvents.NFSE_ISSUED,
                new InvoiceEvents.Payload(5L, 1L, "2026-11"));
    }

    @Test
    void eventoRepetidoNaoPublicaDeNovo() {
        when(gateway.emitir(any())).thenReturn(new NfseResult("777", "COD", null));
        when(idempotent.firstTime(anyString(), anyString())).thenReturn(false);

        handler.handle(evento);

        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.FECHADA);
        verify(outbox, never()).publish(any(), any(), any(), any());
    }

    @Test
    void faturaQueJaTemNotaNemChamaOProvedor() {
        fatura.markNfseIssued("1", "A", null, Instant.now());

        handler.handle(evento);

        verify(gateway, never()).emitir(any());
    }

    @Test
    void notaRecusadaMarcaErroSemRelancar() {
        when(gateway.emitir(any())).thenThrow(new NfseRejectedException("CNPJ irregular"));

        handler.handle(evento);

        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.NFSE_ERRO);
        assertThat(fatura.getNfseError()).contains("CNPJ irregular");
    }

    @Test
    void falhaTemporariaSobeProKafkaTentarDeNovo() {
        when(gateway.emitir(any())).thenThrow(new NfseUnavailableException("timeout"));

        assertThatThrownBy(() -> handler.handle(evento)).isInstanceOf(NfseUnavailableException.class);
        assertThat(fatura.getStatus()).isEqualTo(InvoiceStatus.FECHADA);
    }
}
