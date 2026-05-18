package com.wex.transactions.exception;

import java.util.UUID;

/**
 * Thrown when a {@code PurchaseTransaction} with the given ID does not exist.
 * Maps to HTTP 404 via the global exception handler.
 */
public class TransactionNotFoundException extends RuntimeException {

    public TransactionNotFoundException(UUID id) {
        super("Purchase transaction not found with id: " + id);
    }
}
