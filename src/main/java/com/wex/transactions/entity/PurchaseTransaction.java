package com.wex.transactions.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Persistent representation of a purchase transaction.
 *
 * <p>BigDecimal is used for the purchase amount to guarantee exact decimal
 * arithmetic — Float/Double must never be used for monetary values.</p>
 *
 * <p>The primary key is a UUID assigned by the database layer on first save,
 * satisfying the requirement that each transaction is uniquely identifiable.</p>
 */
@Entity
@Table(name = "purchase_transaction")
public class PurchaseTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /**
     * Free-text description. Max 50 characters enforced at the API layer via
     * Bean Validation; the column length mirrors that constraint.
     */
    @Column(name = "description", nullable = false, length = 50)
    private String description;

    /**
     * The date on which the purchase occurred. Stored as a plain date (no
     * time/zone component) because the Treasury exchange-rate API works at
     * day granularity.
     */
    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    /**
     * Original US-dollar purchase amount. Precision 19, scale 2 gives us
     * cent-level storage for very large amounts without floating-point error.
     */
    @Column(name = "purchase_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal purchaseAmount;

    protected PurchaseTransaction() { }

    public PurchaseTransaction(String description, LocalDate transactionDate, BigDecimal purchaseAmount) {
        this.description = description;
        this.transactionDate = transactionDate;
        this.purchaseAmount = purchaseAmount;
    }


    public UUID getId() { return id; }

    public String getDescription() { return description; }

    public LocalDate getTransactionDate() { return transactionDate; }

    public BigDecimal getPurchaseAmount() { return purchaseAmount; }
}
