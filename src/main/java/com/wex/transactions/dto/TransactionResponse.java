package com.wex.transactions.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Outbound payload returned after a transaction is successfully stored.
 * Contains the server-assigned unique identifier plus all persisted fields.
 */
public class TransactionResponse {

    private UUID id;
    private String description;
    private LocalDate transactionDate;
    private BigDecimal purchaseAmount;

    public TransactionResponse(UUID id, String description, LocalDate transactionDate, BigDecimal purchaseAmount) {
        this.id = id;
        this.description = description;
        this.transactionDate = transactionDate;
        this.purchaseAmount = purchaseAmount;
    }

    public UUID getId() { return id; }
    public String getDescription() { return description; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public BigDecimal getPurchaseAmount() { return purchaseAmount; }
}
