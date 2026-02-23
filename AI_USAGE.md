# AI_USAGE.md

This document records all AI-assisted work, prompts used, and outputs generated
during this technical assessment, as required by the mandatory AI usage policy.

---

## Tool Used
**Claude (Anthropic)** — claude.ai  
Model: Claude Sonnet (2025)

---

## Prompt 1 — OpenAPI Specification

**Prompt:**
> Design an OpenAPI 3.0 specification for POST /api/v1/quotes.
> Include idempotency via Idempotency-Key header, validation constraints on all fields,
> JWT Bearer security, and standard error responses (400, 401, 429, 503).
> Output as openapi.yaml.

**Output:** `openapi.yaml`  
**Changes made:** Added batch endpoint `/quotes/batch`, refined error schema to use RFC 7807 `ProblemDetail`.

---

## Prompt 2 — Spring Boot Service Implementation

**Prompt:**
> Implement a Java Spring Boot 3 Quotes Aggregator service with:
> - REST controller with idempotency header validation
> - JPA entity with UUID primary key and Flyway migration
> - Service layer with Resilience4j circuit breaker, rate limiter, and retry
> - Kafka producer for QuoteIssued events (idempotent producer, acks=all)
> - JWT Bearer authentication filter
> - Micrometer + Prometheus metrics
> - Structured logging with MDC trace context

**Output:** All files under `src/main/java/com/quotes/`  
**Changes made:** Added `QuoteMetrics` custom counters, fallback method for circuit breaker.

---

## Prompt 3 — Unit & Controller Tests

**Prompt:**
> Write JUnit 5 + Mockito unit tests for QuoteService covering:
> - Happy path quote creation
> - Idempotent request returns existing quote
> - QuoteNotFoundException when ID not found
> - Circuit breaker fallback increments metrics
> Write Spring WebMvcTest controller tests covering HTTP 201, 200 (idempotent),
> 400 missing header, 400 validation failure.

**Output:** `QuoteServiceTest.java`, `QuoteControllerTest.java`  
**Changes made:** Added `@DisplayName` annotations for readability.

---

## Prompt 4 — k6 Performance Script

**Prompt:**
> Write a k6 performance test script for POST /api/v1/quotes.
> Include: ramp up to 50 VUs, 3-minute steady state, spike to 200 VUs, ramp down.
> Thresholds: p95 < 500ms, error rate < 1%.
> Validate idempotency by replaying the same Idempotency-Key and checking HTTP 200.
> Use custom k6 metrics counters and trends.

**Output:** `scripts/k6-load-test.js`  
**Changes made:** Added `setup()` health check, random think time, `randomItem` helper.

---

## Prompt 5 — Azure DevOps Pipeline

**Prompt:**
> Create an Azure DevOps pipeline YAML with stages:
> 1. Build (Maven, JaCoCo coverage)
> 2. Container build + Trivy security scan + push to registry
> 3. Integration tests (Testcontainers) + k6 smoke test
> 4. Deploy to AKS staging (develop branch)
> 5. Deploy to AKS production (main branch, requires approval)

**Output:** `azure-pipelines.yml`  
**Changes made:** Added Maven dependency caching, `PodDisruptionBudget` in K8s manifests.

---

## Prompt 6 — Runbook

**Prompt:**
> Write an operations runbook for the Quotes Aggregator service covering:
> incident classification, circuit breaker procedures, database connection issues,
> Kafka lag investigation, rollback steps, and escalation contacts.

**Output:** `RUNBOOK.md` (see below)

---

## Prompt 7 — SQL Task

**Prompt:**
> Write SQL to get the last quote per documentId for a list of 500 IDs.
> Provide 3 variants: ROW_NUMBER window function, DISTINCT ON (PostgreSQL),
> and correlated subquery. Include CREATE INDEX statements with indexing rationale.

**Output:** `sql/last_quote_per_document.sql`  
**Changes made:** Added `CONCURRENTLY` to index creation, `INCLUDE` columns for index-only scan.

---

## Prompt 8 — Integration Event Schema

**Prompt:**
> Design the QuoteIssued event interface for Azure Service Bus / MuleSoft.
> Include JSON Schema definition, example payload, Kafka producer reliability config
> (acks=all, idempotent), Azure Service Bus settings (DLQ, duplicate detection),
> and MuleSoft consumer guidelines.

**Output:** `integration/QuoteIssued-event-schema.yaml`  
**Changes made:** Added `additionalProperties: false` for strict validation, consumer dedup guidance.
