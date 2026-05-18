package com.wex.transactions.controller;

import com.wex.transactions.dto.ConvertedTransactionResponse;
import com.wex.transactions.dto.TransactionResponse;
import com.wex.transactions.exception.ExchangeRateNotFoundException;
import com.wex.transactions.exception.TransactionNotFoundException;
import com.wex.transactions.service.PurchaseTransactionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PurchaseTransactionController.class)
@DisplayName("PurchaseTransactionController")
public class PurchaseTransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PurchaseTransactionService service;

    // ── POST /transactions ───────────────────────────────────────────────────

    @Test
    @DisplayName("POST /transactions returns 201 with all fields when request is valid")
    public void postTransaction_returns201WhenValid() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.createTransaction(any())).thenReturn(
                new TransactionResponse(id, "Hotel stay", LocalDate.of(2026, 1, 15), new BigDecimal("249.99")));

        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Hotel stay",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": 249.99
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.description").value("Hotel stay"))
                .andExpect(jsonPath("$.transactionDate").value("2026-01-15"))
                .andExpect(jsonPath("$.purchaseAmount").value(249.99));
    }

    @Test
    @DisplayName("POST /transactions returns 400 when description exceeds 50 characters")
    public void postTransaction_returns400WhenDescriptionTooLong() throws Exception {
        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "description": "%s",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": 100.00
                                }
                                """, "A".repeat(51))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("50 characters")));
    }

    @Test
    @DisplayName("POST /transactions returns 400 when description is blank")
    public void postTransaction_returns400WhenDescriptionBlank() throws Exception {
        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": 100.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /transactions returns 400 when transactionDate is missing")
    public void postTransaction_returns400WhenDateMissing() throws Exception {
        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Coffee",
                                  "purchaseAmount": 5.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /transactions returns 400 when purchaseAmount is zero")
    public void postTransaction_returns400WhenAmountIsZero() throws Exception {
        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Coffee",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": 0.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("positive")));
    }

    @Test
    @DisplayName("POST /transactions returns 400 when purchaseAmount is negative")
    public void postTransaction_returns400WhenAmountIsNegative() throws Exception {
        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Coffee",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": -10.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /transactions accepts description at exactly 50 characters")
    public void postTransaction_accepts50CharacterDescription() throws Exception {
        String exactly50 = "A".repeat(50);
        UUID id = UUID.randomUUID();
        when(service.createTransaction(any())).thenReturn(
                new TransactionResponse(id, exactly50, LocalDate.of(2026, 1, 15), new BigDecimal("10.00")));

        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "description": "%s",
                                  "transactionDate": "2026-01-15",
                                  "purchaseAmount": 10.00
                                }
                                """, exactly50)))
                .andExpect(status().isCreated());
    }

    // ── GET /transactions/{id}?currency= ────────────────────────────────────

    @Test
    @DisplayName("GET /transactions/{id} returns 200 with all converted fields")
    public void getTransaction_returns200WithConvertedFields() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getTransactionWithConversion(eq(id), eq("Pakistan-Rupee"))).thenReturn(
                new ConvertedTransactionResponse(
                        id,
                        "Hotel stay",
                        LocalDate.of(2026, 1, 15),
                        new BigDecimal("100.00"),
                        new BigDecimal("279.8"),
                        new BigDecimal("27980.00")));

        mockMvc.perform(get("/transactions/{id}", id)
                        .param("currency", "Pakistan-Rupee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.description").value("Hotel stay"))
                .andExpect(jsonPath("$.transactionDate").value("2026-01-15"))
                .andExpect(jsonPath("$.purchaseAmount").value(100.00))
                .andExpect(jsonPath("$.exchangeRate").value(279.8))
                .andExpect(jsonPath("$.convertedAmount").value(27980.00));
    }

    @Test
    @DisplayName("GET /transactions/{id} returns 404 when transaction does not exist")
    public void getTransaction_returns404WhenNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getTransactionWithConversion(eq(id), any()))
                .thenThrow(new TransactionNotFoundException(id));

        mockMvc.perform(get("/transactions/{id}", id)
                        .param("currency", "Pakistan-Rupee"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("not found")));
    }

    @Test
    @DisplayName("GET /transactions/{id} returns 422 when no exchange rate is available")
    public void getTransaction_returns422WhenNoExchangeRate() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getTransactionWithConversion(eq(id), eq("Unknown-Currency")))
                .thenThrow(new ExchangeRateNotFoundException("Unknown-Currency"));

        mockMvc.perform(get("/transactions/{id}", id)
                        .param("currency", "Unknown-Currency"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value(containsString("cannot be converted")));
    }

    @Test
    @DisplayName("GET /transactions/{id} returns 400 when currency param is missing")
    public void getTransaction_returns400WhenCurrencyMissing() throws Exception {
        mockMvc.perform(get("/transactions/{id}", UUID.randomUUID()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /transactions/{id} returns 400 when id is not a valid UUID")
    public void getTransaction_returns400WhenIdIsInvalid() throws Exception {
        mockMvc.perform(get("/transactions/not-a-uuid")
                        .param("currency", "Pakistan-Rupee"))
                .andExpect(status().isBadRequest());
    }
}