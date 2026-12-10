package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Item da fatura: horas de um projeto no mês. Nome e valor/hora são copiados
 * do projeto no fechamento: se alguém mudar o valor depois, a fatura antiga não muda.
 */
@Entity
@Table(name = "invoice_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id")
    private InvoiceEntity invoice;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private String projectName;

    @Column(nullable = false)
    private BigDecimal hours;

    @Column(nullable = false)
    private BigDecimal hourlyRate;

    @Column(nullable = false)
    private BigDecimal amount;

    public InvoiceItemEntity(Long projectId, String projectName, BigDecimal hours, BigDecimal hourlyRate) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.hours = Money.round(hours);
        this.hourlyRate = Money.round(hourlyRate);
        this.amount = Money.round(this.hours.multiply(this.hourlyRate));
    }

    void attachTo(InvoiceEntity invoice) {
        this.invoice = invoice;
    }
}
