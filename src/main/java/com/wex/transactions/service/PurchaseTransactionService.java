package com.wex.transactions.service;

import com.wex.transactions.client.TreasuryExchangeRateClient;
import com.wex.transactions.dto.ConvertedTransactionResponse;
import com.wex.transactions.dto.CreateTransactionRequest;
import com.wex.transactions.dto.TransactionResponse;
import com.wex.transactions.entity.PurchaseTransaction;
import com.wex.transactions.exception.TransactionNotFoundException;
import com.wex.transactions.repository.PurchaseTransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Business logic for purchase transaction management.
 *
 * <p>This layer is responsible for:</p>
 * <ul>
 *   <li>Rounding the incoming purchase amount to the nearest cent before storage.</li>
 *   <li>Looking up a valid exchange rate from the Treasury API.</li>
 *   <li>Computing the converted amount rounded to 2 decimal places.</li>
 * </ul>
 *
 * <p>All database interactions are transactional. The exchange-rate HTTP call
 * is intentionally outside the transaction boundary — it is read-only and
 * should not hold a DB connection open during the network round-trip.</p>
 */
@Service
public class PurchaseTransactionService {

    private final PurchaseTransactionRepository repository;
    private final TreasuryExchangeRateClient exchangeRateClient;
    private static final Logger log = LoggerFactory.getLogger(PurchaseTransactionService.class);


    public PurchaseTransactionService(PurchaseTransactionRepository repository,
                                      TreasuryExchangeRateClient exchangeRateClient) {
        this.repository = repository;
        this.exchangeRateClient = exchangeRateClient;
    }

    /**
     * Persists a new purchase transaction.
     *
     * <p>The purchase amount is rounded to 2 decimal places (HALF_UP) before
     * storage to satisfy the "rounded to the nearest cent" requirement.</p>
     *
     * @param request the validated inbound DTO
     * @return response containing the assigned UUID and all stored fields
     */
    @Transactional
    public TransactionResponse createTransaction(CreateTransactionRequest request) {
        BigDecimal roundedAmount = request.getPurchaseAmount()
                .setScale(2, RoundingMode.HALF_UP);

        log.info("Creating transaction for description '{}', date {}, and amount {}",
                request.getDescription(), request.getTransactionDate(), roundedAmount);
        PurchaseTransaction transaction = new PurchaseTransaction(
                request.getDescription(),
                request.getTransactionDate(),
                roundedAmount
        );

        PurchaseTransaction saved = repository.save(transaction);

        log.info("Transaction created: {}", saved.getId());
        return new TransactionResponse(
                saved.getId(),
                saved.getDescription(),
                saved.getTransactionDate(),
                saved.getPurchaseAmount()
        );
    }

    /**
     * Retrieves a stored transaction and converts it to the target currency.
     *
     * <p>Exchange rate selection follows Requirement #2: the most recent rate
     * that is on or before the purchase date and within the preceding 6 months.
     * The converted amount is rounded to 2 decimal places (HALF_UP).</p>
     *
     * @param id       UUID of the stored transaction
     * @param currency target currency name (e.g. "Real", "Euro")
     * @return the full converted response DTO
     * @throws TransactionNotFoundException  if no transaction exists for {@code id}
     * @throws com.wex.transactions.exception.ExchangeRateNotFoundException
     *         if no valid exchange rate is found
     */
    @Transactional(readOnly = true)
    public ConvertedTransactionResponse getTransactionWithConversion(UUID id, String currency) {
        PurchaseTransaction transaction = repository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException(id));

        log.info("Transaction found: {}. Fetching exchange rate for currency '{}' and purchase date {}",
                transaction.getId(), currency, transaction.getTransactionDate());
        // Fetch rate outside the read-only transaction — pure HTTP call
        BigDecimal exchangeRate = exchangeRateClient.getExchangeRate(
                currency,
                transaction.getTransactionDate()
        );
        log.info("Exchange rate found for currency '{}' and date {}: {}", currency, transaction.getTransactionDate(), exchangeRate);

        BigDecimal convertedAmount = transaction.getPurchaseAmount()
                .multiply(exchangeRate)
                .setScale(2, RoundingMode.HALF_UP);

        log.info("Converted amount for transaction {}: {}", transaction.getId(), convertedAmount);
        return new ConvertedTransactionResponse(
                transaction.getId(),
                transaction.getDescription(),
                transaction.getTransactionDate(),
                transaction.getPurchaseAmount(),
                exchangeRate,
                convertedAmount
        );
    }
}
