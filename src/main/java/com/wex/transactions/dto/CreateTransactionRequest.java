package com.wex.transactions.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Inbound payload for {@code POST /transactions}.
 *
 * <p>Validation rules (enforced by {@code @Valid} in the controller):</p>
 * <ul>
 *   <li>description – required, 1–50 characters</li>
 *   <li>transactionDate – required, must not be a future date</li>
 *   <li>purchaseAmount – required, strictly positive, scale is rounded to cents
 *       by the service layer before persistence</li>
 * </ul>
 */
public class CreateTransactionRequest {

    @NotBlank(message = "Description is required")
    @Size(max = 50, message = "Description must not exceed 50 characters")
    private String description;

    @NotNull(message = "Transaction date is required")
    @PastOrPresent(message = "Transaction date must not be a future date")
    private LocalDate transactionDate;

    @NotNull(message = "Purchase amount is required")
    @DecimalMin(value = "0.01", message = "Purchase amount must be a positive value")
    private BigDecimal purchaseAmount;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }

    public BigDecimal getPurchaseAmount() { return purchaseAmount; }
    public void setPurchaseAmount(BigDecimal purchaseAmount) { this.purchaseAmount = purchaseAmount; }
}
