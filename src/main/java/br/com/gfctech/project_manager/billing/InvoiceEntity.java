package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import br.com.gfctech.project_manager.entity.ClientEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Fatura mensal de um cliente. As transições de status ficam aqui dentro
 * (e não espalhadas em setters) pra não existir fatura em estado impossível.
 */
@Entity
@Table(name = "invoice")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private ClientEntity client;

    @Column(name = "reference_month", nullable = false, length = 7)
    private String referenceMonth;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status;

    @Column(nullable = false)
    private BigDecimal totalHours;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private BigDecimal issRate;

    @Column(nullable = false)
    private BigDecimal issAmount;

    private String idempotencyKey;

    @Column(nullable = false)
    private Instant closedAt;

    @Column(nullable = false)
    private String closedBy;

    private String nfseNumber;
    private String nfseVerificationCode;
    private String nfseUrl;
    private Instant nfseIssuedAt;
    private String nfseError;
    private Instant sentAt;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceItemEntity> items = new ArrayList<>();

    @Version
    private Long version;

    public static InvoiceEntity close(ClientEntity client, String referenceMonth, List<InvoiceItemEntity> items,
            BigDecimal issRate, String idempotencyKey, String closedBy, Instant now) {
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.client = client;
        invoice.referenceMonth = referenceMonth;
        invoice.status = InvoiceStatus.FECHADA;
        invoice.issRate = issRate;
        invoice.idempotencyKey = idempotencyKey;
        invoice.closedBy = closedBy;
        invoice.closedAt = now;
        items.forEach(invoice::addItem);
        invoice.totalHours = items.stream().map(InvoiceItemEntity::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
        invoice.amount = items.stream().map(InvoiceItemEntity::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        invoice.issAmount = Money.round(invoice.amount.multiply(issRate));
        return invoice;
    }

    private void addItem(InvoiceItemEntity item) {
        item.attachTo(this);
        items.add(item);
    }

    public void markNfseIssued(String number, String verificationCode, String url, Instant when) {
        if (status != InvoiceStatus.FECHADA && status != InvoiceStatus.NFSE_ERRO) {
            throw new IllegalStateException("Fatura " + id + " não está aguardando NFS-e (status " + status + ")");
        }
        this.status = InvoiceStatus.NFSE_EMITIDA;
        this.nfseNumber = number;
        this.nfseVerificationCode = verificationCode;
        this.nfseUrl = url;
        this.nfseIssuedAt = when;
        this.nfseError = null;
    }

    public void markNfseFailed(String error) {
        if (status == InvoiceStatus.FECHADA) {
            this.status = InvoiceStatus.NFSE_ERRO;
            this.nfseError = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
        }
    }

    /** Volta pra FECHADA pra tentar emitir de novo. */
    public void retryNfse() {
        if (status != InvoiceStatus.NFSE_ERRO) {
            throw new IllegalStateException("Só dá pra reprocessar fatura com erro na NFS-e.");
        }
        this.status = InvoiceStatus.FECHADA;
        this.nfseError = null;
    }

    public void markSent(Instant when) {
        if (status != InvoiceStatus.NFSE_EMITIDA) {
            throw new IllegalStateException("Fatura " + id + " ainda não tem NFS-e emitida.");
        }
        this.status = InvoiceStatus.ENVIADA;
        this.sentAt = when;
    }

    public boolean awaitingNfse() {
        return status == InvoiceStatus.FECHADA;
    }
}
