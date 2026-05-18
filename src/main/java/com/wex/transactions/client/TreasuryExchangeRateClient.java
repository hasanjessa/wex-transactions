package com.wex.transactions.client;

import com.wex.transactions.exception.ExchangeRateNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Client for the US Treasury Fiscal Data – Rates of Exchange API.
 */
@Component
public class TreasuryExchangeRateClient {

    private static final Logger log = LoggerFactory.getLogger(TreasuryExchangeRateClient.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String CURRENCY_FIELD = "country_currency_desc";

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public TreasuryExchangeRateClient(RestTemplate restTemplate,
                                      @Value("${treasury.api.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public BigDecimal getExchangeRate(String countryCurrencyDesc, LocalDate purchaseDate) {
        LocalDate windowStart = purchaseDate.minusMonths(6);

        URI uri = buildUri(countryCurrencyDesc, windowStart, purchaseDate);
        Map<String, Object> response = fetchResponse(uri);
        List<Map<String, Object>> data = extractData(response);

        return data.stream()
                .filter(entry -> currencyMatches(entry, countryCurrencyDesc))
                .filter(entry -> isWithinWindow(entry, windowStart, purchaseDate))
                .max(Comparator.comparing(
                        entry -> LocalDate.parse((String) entry.get("record_date"), DATE_FMT)))
                .map(entry -> new BigDecimal((String) entry.get("exchange_rate")))
                .orElseThrow(() -> new ExchangeRateNotFoundException(countryCurrencyDesc));
    }

    /**
     * Builds the request URI without letting Spring re-encode the query string.
     */
    private URI buildUri(String countryCurrencyDesc, LocalDate from, LocalDate to) {
        String filter = String.format(
                "%s:eq:%s,record_date:lte:%s,record_date:gte:%s",
                CURRENCY_FIELD,
                countryCurrencyDesc,
                to.format(DATE_FMT),
                from.format(DATE_FMT));

        String fields = CURRENCY_FIELD + ",exchange_rate,record_date";

        String rawUrl = baseUrl
                + "?fields=" + fields
                + "&filter=" + filter;

        return URI.create(rawUrl);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchResponse(URI uri) { 
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON)); 
        
        // Fix 1: Use a standard browser footprint
        headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        
        // Fix 2: Bind the Host header explicitly
        headers.set(HttpHeaders.HOST, uri.getHost());

        // Fix 3: Change Map.class to String.class temporarily to isolate connection vs parsing errors
        ResponseEntity<Map> response = restTemplate.exchange(
            uri, HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        log.info("RAW RESPONSE: {}", response.getBody());

        return response.getBody();
    }


    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractData(Map<String, Object> response) {
        if (response == null || !response.containsKey("data")) {
            return List.of();
        }
        try {
            List<Map<String, Object>> data = (List<Map<String, Object>>) response.get("data");
            if (data.isEmpty()) {
                log.info("DATA SIZE: 0");
                return List.of();
            }
            log.info("DATA SIZE: {}, First ENTRY: {}", data.size(), data.get(0));
            return data;
        } catch (ClassCastException e) {
            log.error("CAST FAILED: {}", e.getMessage());
            return List.of();
        }
    }

    private boolean currencyMatches(Map<String, Object> entry, String countryCurrencyDesc) {
        return countryCurrencyDesc.equalsIgnoreCase((String) entry.get(CURRENCY_FIELD));
    }

    private boolean isWithinWindow(Map<String, Object> entry, LocalDate from, LocalDate to) {
        String dateStr = (String) entry.get("record_date");
        if (dateStr == null) return false;
        LocalDate recordDate = LocalDate.parse(dateStr, DATE_FMT);
        return !recordDate.isBefore(from) && !recordDate.isAfter(to);
    }
}