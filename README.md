# Quotes Aggregator Service

A production-ready Java Spring Boot 3 microservice for aggregating insurance quotes.

## Stack

- **Java 17** + **Spring Boot 3.2**
- **PostgreSQL** + **Flyway** migrations
- **Resilience4j** (Circuit Breaker, Rate Limiter, Retry)
- **Apache Kafka** (idempotent producer, QuoteIssued events)
- **JWT Bearer** authentication
- **Micrometer** + **Prometheus** metrics
- **Kubernetes** (AKS) + HPA + PodDisruptionBudget
- **Azure DevOps** CI/CD pipeline

---

## Quick Start (local)

```bash
# Start all dependencies
docker-compose up -d postgres kafka zookeeper kafka-ui

# Run the application
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Or run everything with Docker Compose
docker-compose up
```

The API will be available at `http://localhost:8080`  
Swagger UI: `http://localhost:8080/swagger-ui.html`  
Kafka UI: `http://localhost:8090`

---

## API Usage

### Create a Quote

```bash
curl -X POST http://localhost:8080/api/v1/quotes \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <your-jwt-token>" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "documentId": "DOC-001",
    "provider": "Acme Insurance",
    "amount": 1250.00,
    "currency": "USD",
    "coverageType": "FULL"
  }'
```

### Get Last Quotes for Multiple Documents

```bash
curl -X POST http://localhost:8080/api/v1/quotes/batch \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '["DOC-001","DOC-002","DOC-003"]'
```

---

## Running Tests

```bash
# Unit tests only
./mvnw test

# All tests with coverage
./mvnw verify

# Coverage report → target/site/jacoco/index.html
```

---

## Performance Tests (k6)

```bash
# Install k6 (macOS)
brew install k6

# Run load test against local
k6 run \
  --env BASE_URL=http://localhost:8080 \
  --env JWT_TOKEN=<token> \
  scripts/k6-load-test.js
```

---

## Project Structure

```
quotes-aggregator/
├── src/
│   ├── main/java/com/quotes/
│   │   ├── controller/        # REST controllers
│   │   ├── service/           # Business logic + resilience
│   │   ├── model/             # Entities + DTOs + Events
│   │   ├── repository/        # Spring Data JPA
│   │   ├── config/            # Security, Kafka, OpenAPI
│   │   ├── metrics/           # Custom Micrometer metrics
│   │   └── exception/         # Exception handlers
│   └── resources/
│       ├── application.yml
│       └── db/migration/      # Flyway SQL migrations
├── k8s/                       # Kubernetes manifests
├── scripts/                   # k6 performance tests
├── sql/                       # SQL reference queries
├── integration/               # Event schema (QuoteIssued)
├── Dockerfile
├── docker-compose.yml
├── azure-pipelines.yml        # CI/CD pipeline
├── openapi.yaml               # OpenAPI 3.0 spec
├── AI_USAGE.md                # Mandatory AI usage documentation
└── RUNBOOK.md                 # Operations runbook
```

---

## Deliverables Checklist

| Task | File | Status |
|------|------|--------|
| 1. OpenAPI 3.0 spec | `openapi.yaml` | ✅ |
| 2. Service implementation | `src/main/java/com/quotes/` | ✅ |
| 3. CI/CD pipeline | `azure-pipelines.yml` | ✅ |
| 4. Integration event schema | `integration/QuoteIssued-event-schema.yaml` | ✅ |
| 5. SQL last quote per document | `sql/last_quote_per_document.sql` | ✅ |
| 6. Unit tests | `src/test/java/com/quotes/` | ✅ |
| 6. k6 performance script | `scripts/k6-load-test.js` | ✅ |
| Mandatory AI usage doc | `AI_USAGE.md` | ✅ |
| Operations runbook | `RUNBOOK.md` | ✅ |
