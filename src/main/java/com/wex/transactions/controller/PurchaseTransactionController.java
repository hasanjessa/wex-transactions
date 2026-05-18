package com.wex.transactions.controller;

import com.wex.transactions.dto.ConvertedTransactionResponse;
import com.wex.transactions.dto.CreateTransactionRequest;
import com.wex.transactions.dto.TransactionResponse;
import com.wex.transactions.service.PurchaseTransactionService;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST API for purchase transactions.
 *
 * <h2>Endpoints</h2>
 *      POST /transactions               Store a new purchase transaction
 *      GET  /transactions/{id}?currency= Retrieve and convert to a target currency
 *
 * This controller is deliberately thin — all business logic and
 * error-generating decisions live in {@link PurchaseTransactionService}.</p>
 */
@RestController
@RequestMapping("/transactions")
public class PurchaseTransactionController {

    private final PurchaseTransactionService service;

    public PurchaseTransactionController(PurchaseTransactionService service) {
        this.service = service;
    }

    private static final Logger log = LoggerFactory.getLogger(PurchaseTransactionController.class);


    /**
     * Store a purchase transaction.
     *
     * <p>Returns {@code 201 Created} with the persisted transaction including
     * its server-assigned UUID.</p>
     *
     * @param request the purchase details; validated via {@code @Valid}
     * @return the created transaction resource
     */
    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(
            @Valid @RequestBody CreateTransactionRequest request) {

        TransactionResponse response = service.createTransaction(request);
        log.info("Transaction created: {}", response);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieve a stored transaction converted to a target currency.
     *
     * <p>Returns {@code 200 OK} with the transaction data and the converted
     * amount. Returns {@code 404} if the transaction does not exist, or
     * {@code 422} if no valid exchange rate is available.</p>
     *
     * @param id       UUID of the stored transaction
     * @param currency target currency name (e.g. {@code Real}, {@code Euro})
     * @return the transaction with conversion details
     */
    @GetMapping("/{id}")
    public ResponseEntity<ConvertedTransactionResponse> getTransaction(
            @PathVariable UUID id,
            @RequestParam String currency) {

        ConvertedTransactionResponse response = service.getTransactionWithConversion(id, currency);
        log.info("Transaction retrieved with conversion: {}", response);
        return ResponseEntity.ok(response);
    }
}
