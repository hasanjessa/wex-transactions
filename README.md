# WEX Purchase Transaction API

A production-grade Spring Boot REST API that stores purchase transactions and retrieves them with real-time currency conversion via the US Treasury Fiscal Data API.

---

## Quick start

**Prerequisites:** Java 17+, Maven 3.8+ (or use the included wrapper)

```bash
# Build and run
mvn spring-boot:run

# Run the full test suite
mvn test
```

The application starts on **http://localhost:8080** with no external database or web server required — H2 runs embedded in the process.

An H2 console is available at **http://localhost:8080/h2-console** during development (JDBC URL: `jdbc:h2:mem:wexdb`, user: `sa`, no password).

---

## API reference

### Store a purchase transaction

```
POST /transactions
Content-Type: application/json
```

**Request body**

| Field             | Type       | Rules                                      |
|-------------------|------------|--------------------------------------------|
| `description`     | string     | Required, 1–50 characters                  |
| `transactionDate` | date       | Required, `YYYY-MM-DD`, not a future date  |
| `purchaseAmount`  | number     | Required, positive, rounded to nearest cent|

**Example request**
```json
{
  "description": "Hotel stay — NYC conference",
  "transactionDate": "2024-03-15",
  "purchaseAmount": 249.99
}
```

**Example response — 201 Created**
```json
{
  "id": "a3f1c2d4-5678-4abc-bdef-0123456789ab",
  "description": "Hotel stay — NYC conference",
  "transactionDate": "2024-03-15",
  "purchaseAmount": 249.99
}
```

**Error responses**

| Status | Condition                         |
|--------|-----------------------------------|
| 400    | Validation failure (see `message`)|

---

### Retrieve a transaction in a target currency

```
GET /transactions/{id}?currency={currencyName}
```

`currencyName` must match a currency name from the [Treasury Rates of Exchange dataset](https://fiscaldata.treasury.gov/datasets/treasury-reporting-rates-exchange/) — for example: `Real`, `Euro`, `Canadian Dollar`, `Peso`.

**Example request**
```
GET /transactions/a3f1c2d4-5678-4abc-bdef-0123456789ab?currency=Real
```

**Example response — 200 OK**
```json
{
  "id": "a3f1c2d4-5678-4abc-bdef-0123456789ab",
  "description": "Hotel stay — NYC conference",
  "transactionDate": "2024-03-15",
  "purchaseAmount": 249.99,
  "exchangeRate": 4.9721,
  "convertedAmount": 1243.01
}
```

**Error responses**

| Status | Condition                                                              |
|--------|------------------------------------------------------------------------|
| 404    | No transaction found for the given UUID                                |
| 422    | No exchange rate available within 6 months on or before purchase date  |

**All error responses share the same shape:**
```json
{
  "timestamp": "2024-03-15T10:30:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Purchase cannot be converted to target currency 'XYZ': ..."
}
```

---

## Architecture

```
controller/  ← HTTP boundary, @Valid, thin delegation
service/     ← All business logic, @Transactional
client/      ← Treasury API integration, rate selection logic
repository/  ← Spring Data JPA (H2 embedded)
entity/      ← JPA-mapped domain objects
dto/         ← API contract (request/response shapes)
exception/   ← Domain exceptions + global error handler
config/      ← Spring beans (RestTemplate)
```

### Key design decisions

**BigDecimal for all monetary values**
`Float` and `Double` cannot represent most decimal fractions exactly (e.g. `0.1 + 0.2 ≠ 0.3`). `BigDecimal` gives exact decimal arithmetic, which is non-negotiable for financial data.

**H2 embedded database**
No external database installation is required to run or test the application. The datasource URL can be swapped to PostgreSQL/MySQL in production by changing `application.properties` — zero code changes needed.

**Rate selection: most recent within 6-month window**
The Treasury API is queried with a date filter (`record_date <= purchaseDate` and `record_date >= purchaseDate - 6 months`). The client then selects the entry with the maximum `record_date`. This satisfies the spec requirement precisely: no exact date match needed, but must be within 6 months and not after the purchase date.

**422 Unprocessable Entity for missing exchange rate**
HTTP 422 is the most accurate status for "the request is valid but the business rule cannot be satisfied." 404 would be misleading (the transaction exists), and 400 would incorrectly imply a malformed request.

**RestTemplate declared as a Spring bean**
This allows `@MockBean` replacement in the integration tests and WireMock to intercept calls — the Treasury URL is externalised to `application.properties` and overridden in `src/test/resources/application.properties`.

---

## Testing strategy

| Layer              | Approach                                              | Class                                        |
|--------------------|-------------------------------------------------------|----------------------------------------------|
| Service unit       | Mockito mocks for repository + Treasury client        | `PurchaseTransactionServiceTest`             |
| Client unit        | WireMock stubs for Treasury HTTP responses            | `TreasuryExchangeRateClientTest`             |
| Controller/E2E     | `@SpringBootTest` + `MockMvc` + WireMock + real H2 DB | `PurchaseTransactionControllerIntegrationTest` |

Run all tests:
```bash
mvn test
```
