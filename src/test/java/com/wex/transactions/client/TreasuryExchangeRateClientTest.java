package com.wex.transactions.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.wex.transactions.exception.ExchangeRateNotFoundException;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.*;

@DisplayName("TreasuryExchangeRateClient")
class TreasuryExchangeRateClientTest {

    private static WireMockServer wireMockServer;
    private TreasuryExchangeRateClient client;

    private static final String BASE_PATH = "/services/api/fiscal_service/v1/accounting/od/rates_of_exchange";

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig().port(8090));
        wireMockServer.start();
        configureFor("localhost", 8090);
    }

    @AfterAll
    static void stopWireMock() {
        wireMockServer.stop();
    }

    @BeforeEach
    void setUp() {
        wireMockServer.resetAll();
        // Note: no SSL config needed here — WireMock is plain HTTP on localhost
        client = new TreasuryExchangeRateClient(
                new RestTemplate(),
                "http://localhost:8090" + BASE_PATH
        );
    }

    // ── Happy path ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("returns exchange rate when a matching record is found")
    void returnsRateWhenFound() {
        stubWithRate("Pakistan-Rupee", "2025-12-31", "279.8");

        BigDecimal rate = client.getExchangeRate("Pakistan-Rupee", LocalDate.of(2026, 3, 15));

        assertThat(rate).isEqualByComparingTo("279.8");
    }

    @Test
    @DisplayName("selects the most recent rate when multiple records are returned")
    void selectsMostRecentRate() {
        String responseBody = """
                {
                  "data": [
                    {"country_currency_desc": "Pakistan-Rupee", "exchange_rate": "282.18", "record_date": "2025-09-30"},
                    {"country_currency_desc": "Pakistan-Rupee", "exchange_rate": "279.8",  "record_date": "2025-12-31"}
                  ],
                  "meta": { "count": 2, "total-count": 2, "total-pages": 1 },
                  "links": {}
                }
                """;
        wireMockServer.stubFor(get(urlPathMatching(BASE_PATH + ".*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(responseBody)));

        // Purchase date 2026-01-15 → window is 2025-07-15 to 2026-01-15
        // 2025-09-30 and 2025-12-31 both qualify; 2025-12-31 is most recent
        BigDecimal rate = client.getExchangeRate("Pakistan-Rupee", LocalDate.of(2026, 1, 15));

        assertThat(rate).isEqualByComparingTo("279.8");
    }

    @Test
    @DisplayName("accepts a rate on a date equal to the purchase date")
    void acceptsRateOnExactPurchaseDate() {
        stubWithRate("Canada-Dollar", "2025-12-31", "1.3542");

        BigDecimal rate = client.getExchangeRate("Canada-Dollar", LocalDate.of(2025, 12, 31));

        assertThat(rate).isEqualByComparingTo("1.3542");
    }

    @Test
    @DisplayName("accepts a rate exactly 6 months before the purchase date")
    void acceptsRateAtSixMonthBoundary() {
        // Purchase date 2026-03-31 → window start is 2025-09-30 (exactly 6 months)
        stubWithRate("Mexico-Peso", "2025-09-30", "17.15");

        BigDecimal rate = client.getExchangeRate("Mexico-Peso", LocalDate.of(2026, 3, 31));

        assertThat(rate).isEqualByComparingTo("17.15");
    }

    @Test
    @DisplayName("ignores rates outside the 6-month window")
    void ignoresRatesOutsideWindow() {
        // record_date 2024-12-31 is more than 6 months before purchase date 2026-03-15
        // so no valid rate should be found
        stubWithRate("Brazil-Real", "2024-12-31", "4.97");

        assertThatThrownBy(() ->
                client.getExchangeRate("Brazil-Real", LocalDate.of(2026, 3, 15)))
                .isInstanceOf(ExchangeRateNotFoundException.class);
    }

    // ── Error cases ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("throws ExchangeRateNotFoundException when data array is empty")
    void throwsWhenNoDataReturned() {
        wireMockServer.stubFor(get(urlPathMatching(BASE_PATH + ".*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "data": [],
                                  "meta": { "count": 0, "total-count": 0, "total-pages": 0 },
                                  "links": {}
                                }
                                """)));

        assertThatThrownBy(() ->
                client.getExchangeRate("Unknown-Currency", LocalDate.of(2026, 3, 15)))
                .isInstanceOf(ExchangeRateNotFoundException.class);
    }

    @Test
    @DisplayName("throws ExchangeRateNotFoundException when response has no data key")
    void throwsWhenResponseDataIsAbsent() {
        wireMockServer.stubFor(get(urlPathMatching(BASE_PATH + ".*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{}")));

        assertThatThrownBy(() ->
                client.getExchangeRate("Brazil-Real", LocalDate.of(2026, 3, 15)))
                .isInstanceOf(ExchangeRateNotFoundException.class);
    }

    @Test
    @DisplayName("country_currency_desc matching is case-insensitive")
    void currencyMatchingIsCaseInsensitive() {
        // Response returns lowercase — request uses standard casing
        stubWithRate("pakistan-rupee", "2025-12-31", "279.8");

        BigDecimal rate = client.getExchangeRate("Pakistan-Rupee", LocalDate.of(2026, 3, 15));

        assertThat(rate).isEqualByComparingTo("279.8");
    }

    // ── Helper ───────────────────────────────────────────────────────────────

    private void stubWithRate(String countryCurrencyDesc, String recordDate, String rate) {
        String body = String.format("""
                {
                  "data": [
                    {
                      "country_currency_desc": "%s",
                      "exchange_rate": "%s",
                      "record_date": "%s"
                    }
                  ],
                  "meta": { "count": 1, "total-count": 1, "total-pages": 1 },
                  "links": {}
                }
                """, countryCurrencyDesc, rate, recordDate);

        wireMockServer.stubFor(get(urlPathMatching(BASE_PATH + ".*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }
}