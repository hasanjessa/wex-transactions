package com.wex.transactions.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Outbound payload for {@code GET /transactions/{id}?currency=}.
 *
 * <p>Includes all fields required by Requirement #2:</p>
 * <ul>
 *   <li>identifier – the stored UUID</li>
 *   <li>description – original description</li>
 *   <li>transactionDate – original purchase date</li>
 *   <li>purchaseAmount – original US-dollar amount</li>
 *   <li>exchangeRate – the rate applied (from the Treasury API)</li>
 *   <li>convertedAmount – purchaseAmount × exchangeRate, rounded to 2 decimal places</li>
 * </ul>
 */
public class ConvertedTransactionResponse {

    private UUID id;
    private String description;
    private LocalDate transactionDate;
    private BigDecimal purchaseAmount;
    private BigDecimal exchangeRate;
    private BigDecimal convertedAmount;

    public ConvertedTransactionResponse(
            UUID id,
            String description,
            LocalDate transactionDate,
            BigDecimal purchaseAmount,
            BigDecimal exchangeRate,
            BigDecimal convertedAmount) {
        this.id = id;
        this.description = description;
        this.transactionDate = transactionDate;
        this.purchaseAmount = purchaseAmount;
        this.exchangeRate = exchangeRate;
        this.convertedAmount = convertedAmount;
    }

    public UUID getId() { return id; }
    public String getDescription() { return description; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public BigDecimal getPurchaseAmount() { return purchaseAmount; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public BigDecimal getConvertedAmount() { return convertedAmount; }
}
