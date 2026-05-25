# Lending Service

[![CI](https://github.com/nserfontein/loan-payment-system/actions/workflows/ci.yml/badge.svg)](https://github.com/nserfontein/loan-payment-system/actions/workflows/ci.yml)

A Spring Boot service that originates loans and records payments against them. Two bounded contexts (Loan Management + Payment Recording) in a single deployable, enforced by Spring Modulith.

## Build, run, test

```bash
./mvnw clean package                                       # build + Spotless + tests
./mvnw spring-boot:run                                     # run (port 8080, prod-safe defaults)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev      # H2 console + verbose SQL
./mvnw verify                                              # tests + JaCoCo + Spotless check
./mvnw spotless:apply                                      # reformat to Google Java Format
```

Docker:

```bash
docker build -t bancx-lending .
docker run --rm -p 8080:8080 bancx-lending
```

### Smoke tests

Start the service, then in a second shell:

```bash
./scripts/smoke.sh                  # run all suites
./scripts/smoke.sh lifecycle        # run a single suite
./scripts/smoke.sh --verbose        # print every response body
BASE_URL=http://staging:8080 ./scripts/smoke.sh
```

Suites: `lifecycle` (create, partial payments, settlement), `idempotency` (fresh key, replay, mismatch), `errors` (settled loan, overpayment, currency mismatch, 404, validation). Each suite is self-contained. See [`scripts/README.md`](scripts/README.md).

### Profiles

| Profile | Activated by | What it enables |
|---|---|---|
| default (prod-safe) | nothing | H2 console off, health-only actuator, no SQL logging |
| dev | `-Dspring-boot.run.profiles=dev` | H2 console at `/h2-console`, formatted SQL, full health details |

## API

| Method | Path | Body | Headers | Response |
|---|---|---|---|---|
| `POST` | `/loans` | `{ "loanAmount": { "amount": 10000.00, "currency": "ZAR" }, "termMonths": 12 }` | - | `201` + `Location` + LoanResponse |
| `GET` | `/loans/{id}` | - | - | `200` + LoanResponse |
| `POST` | `/payments` | `{ "loanId": "<uuid>", "tender": { "amount": 500.00, "currency": "ZAR" } }` | `Idempotency-Key` (optional, max 64 chars) | `201` + PaymentResponse + `X-Idempotent-Replay` |

**Status codes:** `201` created/replay, `400` validation, `404` not found, `409` conflict (overpayment / settled / optimistic lock / idempotency race), `422` semantic rejection (currency mismatch / idempotency key reused with different body).

**Error envelope:** RFC 7807 `application/problem+json` with stable `type` URNs (`urn:problem-type:<slug>`). Validation errors include a per-field `errors` map.

```bash
# Create a 1000 ZAR / 6-month loan
curl -s -X POST http://localhost:8080/loans \
    -H 'Content-Type: application/json' \
    -d '{"loanAmount": {"amount": 1000.00, "currency": "ZAR"}, "termMonths": 6}'

# Record a 250 ZAR payment (idempotent)
curl -s -X POST http://localhost:8080/payments \
    -H 'Content-Type: application/json' \
    -H 'Idempotency-Key: 0c4a8d6f-2c3b-4e0d-9c61-3c2a7a3d7e95' \
    -d '{"loanId": "<uuid>", "tender": {"amount": 250.00, "currency": "ZAR"}}'
```

**Swagger UI:** <http://localhost:8080/swagger-ui.html> | **OpenAPI JSON:** <http://localhost:8080/v3/api-docs>

**Actuator:** `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/applicationmodules` (live Modulith module graph)

## Architecture

Two bounded contexts communicate one-directionally (Payment -> Loan) through published ports:

```mermaid
graph LR
    P[Payment] -->|loan :: port| L[Loan]
    P -.-> C[Common]
    L -.-> C
```

Payment can ONLY import from `loan :: port` (the `loan.api.port` named interface). It cannot reach into `loan.application`, `loan.domain`, `loan.infrastructure`, or `loan.api` itself. Spring Modulith's `ApplicationModules.verify()` enforces this on every build and auto-generates PlantUML + AsciiDoc module diagrams to `target/spring-modulith-docs/`.

### Bounded contexts

| Context | Owns | Language | Events |
|---|---|---|---|
| **Loan Management** | Loan aggregate, lifecycle (`ACTIVE`/`SETTLED`), payment application invariants, ACL translation (UUID -> `LoanId`) | balance, settled, applied | `LoanCreatedEvent`, `LoanPaymentAppliedEvent`, `LoanSettledEvent` |
| **Payment Recording** | Payment entity, recording of tenders | tender, recorded, loanReference | `PaymentRecordedEvent` (audit only) |
| **Shared kernel** | `Money`, `DomainEvent`, `CurrencyMismatchException` | money, currency | - |

### DDD patterns

| Pattern | Implementation |
|---|---|
| **Aggregate root** | `Loan` is a pure POJO (zero JPA/Spring imports). Mutation only via `applyPayment`; events buffer into `pendingEvents` and drain post-save. See [ADR-013](ADR.md#adr-013-dual-model-ddd-on-loan-pragmatic-jpa-coupled-on-payment) |
| **Anti-corruption layer** | `LoanCommandService` (Vernon-orthodox: inside the downstream context). Translates UUID -> `LoanId` at the port boundary |
| **Published port** | `LoanCommandPort` (sync apply, returns `LoanSnapshot`) + `LoanQueryPort`. Modulith `@NamedInterface("port")` enforces the boundary |
| **Value object** | `Money` (currency-aware, immutable), `LoanTerm`, `LoanId`/`PaymentId`/`LoanReference` (typed IDs) |
| **CQRS** | `LoanService` (writes) / `LoanReadService` (internal reads) / `LoanQueryService` (cross-context reads). Distinct projections: `LoanView` (internal) vs `LoanSnapshot` (published) |
| **Repository** | `LoanRepository` is a pure domain interface (zero Spring imports); `PaymentRepository` is `@NoRepositoryBean` extending `CrudRepository` (pragmatic). JPA adapters in `infrastructure/` |
| **Idempotency** | `Idempotency-Key` header with body-binding hash, race-safe write via `saveAndFlush`, 422-vs-409 split |
| **Domain events** | Per-aggregate stream in `domain_events` with `(aggregate_type, aggregate_id, sequence_number)`. Tracked by Spring Modulith's `EventPublicationRegistry` for retry-on-failure |
| **Dual-model persistence** | Loan: pure-POJO domain class + separate `LoanJpaEntity` (Vernon). Payment: annotations on the domain class (Khorikov). Both in one codebase to make the trade-off visible |

### Project layout

```
com.bancx.lending
  common/                            OPEN Modulith module (shared platform)
    domain/                          Money, DomainEvent, CurrencyMismatchException
    api/                             MoneyDto
    web/                             GlobalExceptionHandler, ProblemDetails, OpenApiConfig
    eventstore/                      DomainEventRecord, EventStoreListener
    observability/                   DomainEventLogger
  loan/                              Loan Management (Modulith module)
    api/                             LoanController, DTOs, LoanExceptionHandler
      port/                          @NamedInterface("port") - cross-context surface
        LoanCommandPort, LoanQueryPort, LoanSnapshot
    application/                     LoanService, LoanReadService, LoanQueryService, LoanCommandService
    domain/                          Loan (pure POJO), LoanId, LoanTerm, LoanStatus, events, exceptions
    infrastructure/                  LoanJpaEntity, LoanJpaRepository, JpaLoanRepositoryAdapter
  payment/                           Payment Recording (Modulith module)
    api/                             PaymentController, DTOs, PaymentExceptionHandler
    application/                     PaymentService, idempotency exceptions
    domain/                          Payment, PaymentId, LoanReference, PaymentRecordedEvent
    infrastructure/                  PaymentJpaRepository, IdempotencyRecord, IdempotencyKeyRepository
```

## Tech stack

Java 21, Spring Boot 4.0, Spring Modulith 2.0, Flyway, H2 (in-memory), springdoc-openapi 3.0, JaCoCo, Spotless (Google Java Format).

## Architecture decisions

Full rationale in [`ADR.md`](ADR.md), grouped by theme:

**Domain model:** [Money value object](ADR.md#adr-001-money-value-object-instead-of-raw-bigdecimal), [hand-rolled vs library](ADR.md#adr-002-hand-rolled-money-vs-jsr-354--joda-money), [dual-model DDD on Loan, pragmatic JPA on Payment](ADR.md#adr-003-dual-model-ddd-on-loan-pragmatic-jpa-coupled-on-payment)

**Bounded contexts:** [two contexts, one process](ADR.md#adr-004-two-bounded-contexts-one-bounded-process), [synchronous command port](ADR.md#adr-005-synchronous-command-port-as-the-cross-context-bridge), [port purity](ADR.md#adr-006-cross-context-port-purity---loanqueryport-returns-optional)

**Events:** [per-context mechanism](ADR.md#adr-007-domain-events---per-context-mechanism), [event-store seed](ADR.md#adr-008-event-store-seed--snapshot-on-aggregate-not-full-event-sourcing), [Modulith event-publication registry](ADR.md#adr-009-spring-modulith-event-publication-registry-for-the-domain-event-pipeline)

**API:** [RFC 7807 ProblemDetail](ADR.md#adr-010-rfc-7807-problemdetail-instead-of-a-hand-rolled-error-envelope), [idempotency design](ADR.md#adr-011-idempotency-design---body-binding-hash-race-safe-write-422-vs-409-matrix), [optimistic locking](ADR.md#adr-012-optimistic-locking-on-loan-for-concurrent-payments)

**Platform:** [Boot 4.0 + Java 21](ADR.md#adr-013-spring-boot-40--java-21), [Modulith enforcement](ADR.md#adr-014-spring-modulith-for-boundary-enforcement), [OSIV=false](ADR.md#adr-015-springjpaopen-in-viewfalse)

## Test pyramid

| Layer | Tests | Scope |
|---|---|---|
| Domain (no Spring) | `LoanTest`, `LoanTermTest`, `PaymentTest`, `MoneyTest` | Invariants, settlement, cross-currency rejection, value-object semantics |
| Service (Mockito) | `LoanServiceTest`, `LoanQueryServiceTest`, `LoanReadServiceTest`, `PaymentServiceTest` | Command side, cross-context ports, idempotency |
| Repository (`@DataJpaTest`) | `LoanJpaRepositoryTest` | Persistence round-trip, `Money` embeddable, optimistic-lock collision |
| Web (`@WebMvcTest`) | `LoanControllerTest`, `PaymentControllerTest` | REST contract, error mapping, idempotency headers |
| Integration (`@SpringBootTest`) | `EndToEndIntegrationTest`, `PaymentRollbackIntegrationTest`, `DomainEventPublicationTest`, `EventStoreIntegrationTest` | Full lifecycle, rollback, event pipeline |
| Real server (`RANDOM_PORT`) | `RealServerSmokeTest` | Catches `@ControllerAdvice` auto-discovery regressions that MockMvc misses |
| Architecture | `ArchitectureTest` | Spring Modulith `verify()` + module documentation generation |

JaCoCo report: `target/site/jacoco/index.html` (generated on `./mvnw verify`). CI prints the summary on every build.

## Out of scope

Production extensions documented for completeness, not as TODO items.

| Area | Items |
|---|---|
| **Packaging** | Maven multi-module split, polyrepo split, async coordination via Kafka, full event sourcing, DB-side sequence allocation, foreign-key constraints |
| **Reliability** | Resilience4j circuit breaker/retry on cross-context calls, idempotency-key TTL sweep |
| **Security** | Spring Security 6 + OAuth2 Resource Server, secrets management (Vault/AWS SM) |
| **Observability** | Structured JSON logging, OpenTelemetry distributed tracing, Prometheus/OTLP metrics export |
| **Build/deploy** | GraalVM Native Image, Spring Boot Buildpacks, Flyway CI gates |
| **Features** | Interest accrual, multi-currency conversion, statement-of-account API, pagination |
