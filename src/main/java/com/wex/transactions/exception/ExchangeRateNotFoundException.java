package com.wex.transactions.exception;

/**
 * Thrown when the Treasury API returns no exchange rate for the requested
 * currency that is both on or before the purchase date and within 6 months.
 *
 * <p>Maps to HTTP 422 (Unprocessable Entity) — the request is valid but the
 * business rule cannot be satisfied with the available data.</p>
 */
public class ExchangeRateNotFoundException extends RuntimeException {

    public ExchangeRateNotFoundException(String currency) {
        super("Purchase cannot be converted to target currency '" + currency
                + "': no exchange rate available within 6 months of or before the purchase date.");
    }
}
