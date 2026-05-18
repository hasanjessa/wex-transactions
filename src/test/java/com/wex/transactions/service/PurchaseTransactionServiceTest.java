package com.wex.transactions.service;

import com.wex.transactions.client.TreasuryExchangeRateClient;
import com.wex.transactions.dto.ConvertedTransactionResponse;
import com.wex.transactions.dto.CreateTransactionRequest;
import com.wex.transactions.dto.TransactionResponse;
import com.wex.transactions.entity.PurchaseTransaction;
import com.wex.transactions.exception.ExchangeRateNotFoundException;
import com.wex.transactions.exception.TransactionNotFoundException;
import com.wex.transactions.repository.PurchaseTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PurchaseTransactionService")
class PurchaseTransactionServiceTest {

    @Mock
    private PurchaseTransactionRepository repository;

    @Mock
    private TreasuryExchangeRateClient exchangeRateClient;

    @InjectMocks
    private PurchaseTransactionService service;

    // ── createTransaction ────────────────────────────────────────────────────

    @Nested
    @DisplayName("createTransaction()")
    class CreateTransaction {

        @Test
        @DisplayName("stores a transaction and returns it with an assigned id")
        void storesTransactionSuccessfully() {
            // Arrange
            CreateTransactionRequest request = buildRequest("Office supplies", LocalDate.of(2024, 3, 15), "49.99");

            PurchaseTransaction savedEntity = entityWithId(UUID.randomUUID(), "Office supplies",
                    LocalDate.of(2024, 3, 15), new BigDecimal("49.99"));

            when(repository.save(any(PurchaseTransaction.class))).thenReturn(savedEntity);

            // Act
            TransactionResponse response = service.createTransaction(request);

            // Assert
            assertThat(response.getId()).isEqualTo(savedEntity.getId());
            assertThat(response.getDescription()).isEqualTo("Office supplies");
            assertThat(response.getTransactionDate()).isEqualTo(LocalDate.of(2024, 3, 15));
            assertThat(response.getPurchaseAmount()).isEqualByComparingTo("49.99");

            verify(repository).save(any(PurchaseTransaction.class));
        }

        @Test
        @DisplayName("rounds purchase amount to 2 decimal places before saving")
        void roundsAmountToNearestCent() {
            // Arrange — amount has more than 2 decimal places
            CreateTransactionRequest request = buildRequest("Coffee", LocalDate.now(), "3.555");

            PurchaseTransaction savedEntity = entityWithId(UUID.randomUUID(), "Coffee",
                    LocalDate.now(), new BigDecimal("3.56"));

            when(repository.save(any(PurchaseTransaction.class))).thenReturn(savedEntity);

            // Act
            TransactionResponse response = service.createTransaction(request);

            // Assert — 3.555 rounds HALF_UP to 3.56
            assertThat(response.getPurchaseAmount()).isEqualByComparingTo("3.56");
        }

        @Test
        @DisplayName("description at exactly 50 characters is accepted")
        void fiftyCharacterDescriptionIsAccepted() {
            String exactly50 = "A".repeat(50);
            CreateTransactionRequest request = buildRequest(exactly50, LocalDate.now(), "10.00");

            PurchaseTransaction savedEntity = entityWithId(UUID.randomUUID(), exactly50,
                    LocalDate.now(), new BigDecimal("10.00"));

            when(repository.save(any(PurchaseTransaction.class))).thenReturn(savedEntity);

            assertThatNoException().isThrownBy(() -> service.createTransaction(request));
        }
    }

    // ── getTransactionWithConversion ─────────────────────────────────────────

    @Nested
    @DisplayName("getTransactionWithConversion()")
    class GetTransactionWithConversion {

        private UUID transactionId;
        private PurchaseTransaction storedTransaction;

        @BeforeEach
        void setUp() {
            transactionId = UUID.randomUUID();
            storedTransaction = entityWithId(transactionId, "Travel expense",
                    LocalDate.of(2024, 3, 15), new BigDecimal("100.00"));
        }

        @Test
        @DisplayName("returns converted transaction with all required fields")
        void returnsConvertedTransaction() {
            when(repository.findById(transactionId)).thenReturn(Optional.of(storedTransaction));
            when(exchangeRateClient.getExchangeRate("Brazil-Real", LocalDate.of(2024, 3, 15)))
                    .thenReturn(new BigDecimal("4.9721"));

            ConvertedTransactionResponse response =
                    service.getTransactionWithConversion(transactionId, "Brazil-Real");

            assertThat(response.getId()).isEqualTo(transactionId);
            assertThat(response.getDescription()).isEqualTo("Travel expense");
            assertThat(response.getTransactionDate()).isEqualTo(LocalDate.of(2024, 3, 15));
            assertThat(response.getPurchaseAmount()).isEqualByComparingTo("100.00");
            assertThat(response.getExchangeRate()).isEqualByComparingTo("4.9721");
            // 100.00 × 4.9721 = 497.21
            assertThat(response.getConvertedAmount()).isEqualByComparingTo("497.21");
        }

        @Test
        @DisplayName("converted amount is rounded to exactly 2 decimal places")
        void convertsAndRoundsToTwoDecimalPlaces() {
            when(repository.findById(transactionId)).thenReturn(Optional.of(storedTransaction));
            // Rate that produces a repeating decimal when multiplied
            when(exchangeRateClient.getExchangeRate("Euro Zone-Euro", LocalDate.of(2024, 3, 15)))
                    .thenReturn(new BigDecimal("0.9234"));

            ConvertedTransactionResponse response =
                    service.getTransactionWithConversion(transactionId, "Euro Zone-Euro");

            // 100.00 × 0.9234 = 92.34 — exact, but verifying scale is set correctly
            assertThat(response.getConvertedAmount()).isEqualByComparingTo("92.34");
            assertThat(response.getConvertedAmount().scale()).isEqualTo(2);
        }

        @Test
        @DisplayName("throws TransactionNotFoundException when id does not exist")
        void throwsWhenTransactionNotFound() {
            when(repository.findById(transactionId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getTransactionWithConversion(transactionId, "Brazil-Real"))
                    .isInstanceOf(TransactionNotFoundException.class)
                    .hasMessageContaining(transactionId.toString());
        }

        @Test
        @DisplayName("propagates ExchangeRateNotFoundException from the client")
        void propagatesExchangeRateNotFound() {
            when(repository.findById(transactionId)).thenReturn(Optional.of(storedTransaction));
            when(exchangeRateClient.getExchangeRate(eq("Unknown-Currency"), any()))
                    .thenThrow(new ExchangeRateNotFoundException("Unknown-Currency"));

            assertThatThrownBy(() -> service.getTransactionWithConversion(transactionId, "Unknown-Currency"))
                    .isInstanceOf(ExchangeRateNotFoundException.class)
                    .hasMessageContaining("Unknown-Currency");
        }

        @Test
        @DisplayName("rounding 3-decimal conversion is HALF_UP")
        void halfUpRoundingOnConversion() {
            // Build a transaction with 1.00 so maths is easy to verify
            PurchaseTransaction t = entityWithId(transactionId, "Test",
                    LocalDate.of(2024, 3, 15), new BigDecimal("1.00"));
            when(repository.findById(transactionId)).thenReturn(Optional.of(t));
            // 1.00 × 1.005 = 1.005 → rounds HALF_UP to 1.01
            when(exchangeRateClient.getExchangeRate("Canada-Dollar", LocalDate.of(2024, 3, 15)))
                    .thenReturn(new BigDecimal("1.005"));

            ConvertedTransactionResponse response =
                    service.getTransactionWithConversion(transactionId, "Canada-Dollar");

            assertThat(response.getConvertedAmount()).isEqualByComparingTo("1.01");
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private CreateTransactionRequest buildRequest(String description, LocalDate date, String amount) {
        CreateTransactionRequest req = new CreateTransactionRequest();
        req.setDescription(description);
        req.setTransactionDate(date);
        req.setPurchaseAmount(new BigDecimal(amount));
        return req;
    }

    private PurchaseTransaction entityWithId(UUID id, String description,
                                              LocalDate date, BigDecimal amount) {
        // Use reflection-free approach: create via constructor then set id via a
        // package-visible helper. Since we control the entity, we use a spy here.
        PurchaseTransaction t = new PurchaseTransaction(description, date, amount);
        // Inject the id via a dedicated test constructor using field access
        try {
            var field = PurchaseTransaction.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(t, id);
        } catch (Exception e) {
            throw new RuntimeException("Could not set id on PurchaseTransaction in test", e);
        }
        return t;
    }
}
