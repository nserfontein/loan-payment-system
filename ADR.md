# Architecture Decisions

Grouped by theme. Cross-referenced from `README.md`.

**Domain model**

| # | Decision |
|---|---|
| [ADR-001](#adr-001-money-value-object-instead-of-raw-bigdecimal) | `Money` value object instead of raw `BigDecimal` |
| [ADR-002](#adr-002-hand-rolled-money-vs-jsr-354--joda-money) | Hand-rolled `Money` vs JSR-354 / Joda-Money |
| [ADR-003](#adr-003-dual-model-ddd-on-loan-pragmatic-jpa-coupled-on-payment) | Dual-model DDD on Loan, pragmatic JPA-coupled on Payment |

**Bounded contexts and coordination**

| # | Decision |
|---|---|
| [ADR-004](#adr-004-two-bounded-contexts-one-bounded-process) | Two bounded contexts, one bounded process |
| [ADR-005](#adr-005-synchronous-command-port-as-the-cross-context-bridge) | Synchronous command port as the cross-context bridge |
| [ADR-006](#adr-006-cross-context-port-purity---loanqueryport-returns-optional) | Cross-context port purity - `LoanQueryPort` returns `Optional` |

**Domain events and persistence**

| # | Decision |
|---|---|
| [ADR-007](#adr-007-domain-events---per-context-mechanism) | Domain events - per-context mechanism |
| [ADR-008](#adr-008-event-store-seed--snapshot-on-aggregate-not-full-event-sourcing) | Event-store seed + snapshot-on-aggregate, not full event sourcing |
| [ADR-009](#adr-009-spring-modulith-event-publication-registry-for-the-domain-event-pipeline) | Spring Modulith event-publication registry for the domain-event pipeline |

**API and reliability**

| # | Decision |
|---|---|
| [ADR-010](#adr-010-rfc-7807-problemdetail-instead-of-a-hand-rolled-error-envelope) | RFC 7807 `ProblemDetail` instead of a hand-rolled error envelope |
| [ADR-011](#adr-011-idempotency-design---body-binding-hash-race-safe-write-422-vs-409-matrix) | Idempotency design - body-binding hash, race-safe write, 422-vs-409 matrix |
| [ADR-012](#adr-012-optimistic-locking-on-loan-for-concurrent-payments) | Optimistic locking on `Loan` for concurrent payments |

**Platform**

| # | Decision |
|---|---|
| [ADR-013](#adr-013-spring-boot-40--java-21) | Spring Boot 4.0 + Java 21 |
| [ADR-014](#adr-014-spring-modulith-for-boundary-enforcement) | Spring Modulith for boundary enforcement |
| [ADR-015](#adr-015-springjpaopen-in-viewfalse) | `spring.jpa.open-in-view=false` |

---

## ADR-001: `Money` value object instead of raw `BigDecimal`

Money is an `@Embeddable` value object (`amount + currencyCode`). The domain layer transacts in `Money`; raw `BigDecimal` only appears inside the REST `MoneyDto` wire shape.

Catches three bug classes at compile time: cross-currency arithmetic raises `CurrencyMismatchException` (422) instead of producing a wrong number; `BigDecimal` cannot accidentally be passed where `Money` is expected; scale is normalised to each currency's default fractional digits (JPY: 0, USD/EUR/ZAR: 2, BHD: 3) in one place.

## ADR-002: Hand-rolled `Money` vs JSR-354 / Joda-Money

The hand-rolled `Money` is ~80 lines and zero dependencies. JSR-354/Moneta is ~5MB with transitives; Joda-Money is ~200KB.

Hand-rolled is the right call because the value-object pattern is part of the contract being demonstrated (a library hides it), the whole API fits in one file, and nothing the libraries buy (multi-currency conversion, locale-aware formatting, perf at scale) is exercised. A future swap to Joda-Money or JSR-354 would be a single-file change - the interface the rest of the codebase sees is small.

## ADR-003: Dual-model DDD on Loan, pragmatic JPA-coupled on Payment

There is a genuine debate in the DDD community about whether the domain layer should be free of persistence annotations. We demonstrate both patterns, one per context.

**Loan context: Vernon-aligned dual-model.** `Loan` (`loan.domain`) is a pure POJO with zero JPA/Spring imports. A separate `LoanJpaEntity` in `loan.infrastructure` carries the JPA annotations; `JpaLoanRepositoryAdapter` translates between the two. `LoanRepository` is a pure domain interface. Events buffer into the aggregate's `pendingEvents` and the adapter drains them post-save.

**Payment context: Khorikov-style JPA-coupled.** `Payment` IS the JPA entity. `PaymentRepository` extends `CrudRepository`. `PaymentService` publishes events directly. No translators, no dual classes.

**Why both:** For an aggregate with deep invariants likely to outlive the framework choice (Loan), pure POJO is worth the translator cost. For a record-of-fact entity (Payment), the dual-model overhead doesn't pay back. Holding both in one codebase makes the trade-off visible.

**Partial-purity compromise:** `LoanId` and `Money` carry `@Embeddable` because they're used inside JPA entities. The annotations are dormant when these types appear in the pure-POJO `Loan` and active only under `@Entity` classes. A separate `LoanIdJpa`/`MoneyJpa` would double-define every attribute for marginal purity gain.

**Why hand-rolled mapping, not MapStruct:** The translation is 7 flat fields across two methods. MapStruct pays off with dozens of entities and complex nested mappings; for one aggregate it's overhead.

## ADR-004: Two bounded contexts, one bounded process

`loan/` and `payment/` are genuine bounded contexts with their own vocabularies and Spring Modulith-enforced isolation. They communicate one-directionally and synchronously:

- **Published apply port** (`LoanCommandPort.applyPayment`) returns the post-apply `LoanSnapshot` in-band. The ACL translation (UUID -> `LoanId`) lives inside the downstream context per Vernon's placement.
- **Published read port** (`LoanQueryPort` + `LoanSnapshot`) lets any cross-context caller read loan state without the apply path. Port signatures carry raw `UUID` and `String` status - no `loan.domain` types cross the boundary.
- **Audit event** (`PaymentRecordedEvent`) is published for the event store only. No cross-context handler listens for it.

They deploy as one Spring Boot app today. The boundary is where a future split to two deployables (Kafka, separate databases) would land.

## ADR-005: Synchronous command port as the cross-context bridge

Cross-context coordination is a synchronous in-band call on `LoanCommandPort.applyPayment(loanId, tender)` returning `LoanSnapshot`. The event-driven alternative (Payment publishes event, Loan-side listener consumes, Payment re-queries for snapshot) was rejected:

1. **One-directional dependency.** Payment depends on `loan :: port`; Loan depends on nothing in Payment. An event-driven shape would either host the listener in a third module (non-orthodox ACL placement) or create a Loan -> Payment dependency on the event type, forming a cycle.
2. **Post-apply state returned in-band.** No second read, no implicit dependency on listener execution order.
3. **ACL placement.** The translation lives in `LoanCommandService`, inside the protected module, per Vernon.

**Kafka-readiness:** The interface contract (`loanId + tender -> snapshot`) survives an async migration. The sync port is the same shape the future async port targets - just with the network replacing the call stack.

## ADR-006: Cross-context port purity - `LoanQueryPort` returns `Optional`

`LoanQueryPort.findLoanById(UUID)` returns `Optional<LoanSnapshot>` rather than throwing `LoanNotFoundException`. Throwing a `loan.domain` exception across the port violates the "no loan.domain transitively" boundary. Callers decide what an absent loan means in their own context. The loan-internal `LoanReadService` keeps the throwing variant for `GET /loans/{id}`.

`LoanQueryPort` has no production callers today - the apply path returns the snapshot in-band. The port is published because CQRS port separation is part of the contract: a future read-only consumer acquires read capability without inheriting write capability.

## ADR-007: Domain events - per-context mechanism

The two contexts publish events differently on purpose (see [ADR-003](#adr-003-dual-model-ddd-on-loan-pragmatic-jpa-coupled-on-payment)).

**Loan (pure-POJO):** The aggregate buffers events into `pendingEvents` during state changes. The JPA adapter drains and publishes them post-save. The domain class has zero Spring imports.

**Payment (JPA-coupled):** `PaymentService` publishes `PaymentRecordedEvent` directly via `ApplicationEventPublisher` after save. No aggregate buffering - the application layer is the natural publication point.

**Common path:** `DomainEventLogger` logs every event at INFO. `EventStoreListener` persists every event to `domain_events`. Both listen at the `DomainEvent` interface level, context-agnostic.

## ADR-008: Event-store seed + snapshot-on-aggregate, not full event sourcing

`Loan` stores `currentBalance` directly (a snapshot on the aggregate). Alongside that, every `DomainEvent` is persisted to `domain_events` with `(aggregate_type, aggregate_id, sequence_number)` and a unique constraint.

The Loan stream is complete for an event-sourced replay: `LoanPaymentAppliedEvent` carries the applied amount and new balance, so folding the stream reconstructs state without consulting the Payment stream. Cross-aggregate causation lives in the ACL handler, not in either stream.

This is a transactional audit log with the schema shape of an event store, not a full ES implementation. The aggregate snapshot beats event folding on a small dataset. The schema is ES-shaped and the streams are complete; state reducers, projection rebuild, and replay idempotency are the next step.

## ADR-009: Spring Modulith event-publication registry for the domain-event pipeline

`EventStoreListener` is a `@TransactionalEventListener(AFTER_COMMIT)` + `@Transactional(REQUIRES_NEW)` tracked by Spring Modulith's `EventPublicationRegistry`. The registry writes a row to `event_publication` inside the publisher's transaction; on listener success it removes the row, on failure the row stays for retry.

**Why the registry instead of a plain in-tx listener:**

1. **Retry-on-failure.** The publisher commits while the audit insert can fail transiently. An in-tx listener would roll back the publisher too - losing a real payment because the audit log was temporarily unavailable. Trade-off: audit consistency relaxes from "atomic with publisher" to "eventually consistent with retry".
2. **Kafka-readiness.** The `event_publication` table is a transactional outbox. `spring-modulith-events-kafka` drains it to a broker with the same retry semantics.
3. **Framework-canonical.** This is the standard Spring shape for durable event publication in modular monoliths.

**Semantics:** AFTER_COMMIT + synchronous (no `@Async`) so in-test assertions are deterministic. Each invocation opens its own REQUIRES_NEW transaction. If the publisher rolls back, the `event_publication` row rolls back with it and the listener never fires.

**Sequence numbering:** Multiple events from one `applyPayment` call fire sequentially, each in its own committed transaction. The second invocation sees the first row's sequence and computes `MAX + 1`. The unique constraint on `(aggregate_id, sequence_number)` guards against concurrent writers.

## ADR-010: RFC 7807 `ProblemDetail` instead of a hand-rolled error envelope

The three `@RestControllerAdvice` classes return `ProblemDetail` with `application/problem+json`. Each problem class has a stable `type` URN (`urn:problem-type:<slug>`) that callers can branch on without parsing English strings.

Why `ProblemDetail` over a hand-rolled `ErrorResponse`:

1. **IETF standard** (RFC 7807), widely adopted in financial-services APIs.
2. **Spring Boot ships first-class support** - wire shape, content negotiation, and extensibility (`setProperty("errors", ...)`) without glue code.
3. **The `type` URN is forward-compatible.** Migrating to dereferenceable URLs is a one-line change.

**Direct `@ExceptionHandler` methods, not `extends ResponseEntityExceptionHandler`.** The convenience base class is a known regression vector: an `@ControllerAdvice` extending it can be skipped by real servlet discovery while passing `@WebMvcTest` slices. `RealServerSmokeTest` (real Tomcat, `RANDOM_PORT`) pins against this regression.

## ADR-011: Idempotency design - body-binding hash, race-safe write, 422-vs-409 matrix

`POST /payments` accepts an optional `Idempotency-Key` header. Three things shape the contract:

1. **Body-binding via `request_hash`.** SHA-256 of the canonical request (`loanReference|amount|currency`). A retry with the same key but different body gets `422` (`IdempotencyKeyMismatchException`) per the IETF idempotency-key draft. The canonical form avoids spurious mismatches from JSON whitespace/key-ordering differences.

2. **Race-safe write via `saveAndFlush` + catch.** Two concurrent requests both pass the replay check. The idempotency record is written with `saveAndFlush` so the unique constraint fires synchronously. The loser catches `DataIntegrityViolationException`, throws `IdempotencyKeyConflictException` (`409`), and its transaction rolls back entirely. A subsequent retry lands on the replay path.

3. **Optimistic lock as second guard.** Even without an idempotency key, two concurrent payments against the same loan hit the `@Version` collision (`409 Concurrent Modification`).

The 422-vs-409 split lets a client distinguish "your key/body pair is logically wrong" from "you raced yourself, retry to receive the recorded response".

**Stored body trade-off:** The persisted response body couples the idempotency record to the wire format. A future field rename on `PaymentResponse` would surface stale shape on replay. The production move is to persist normalised fields plus a schema version and rebuild on replay.

## ADR-012: Optimistic locking on `Loan` for concurrent payments

A `@Version` field on `Loan`. Two concurrent payments that both read at version N: the first to save advances to N+1; the second gets `ObjectOptimisticLockingFailureException`, mapped to `409 Conflict` with "retry the payment". Exercised by `LoanJpaRepositoryTest.optimisticLockCollisionRejectsStaleWriter` and the 409 mapping by `PaymentControllerTest.postReturns409OnOptimisticLock`. Pessimistic locking (`SELECT ... FOR UPDATE`) is the alternative when contention on a hot row is the norm; for ordinary payment traffic optimistic + retry is lighter.

## ADR-013: Spring Boot 4.0 + Java 21

Spring Boot 4.0 on Java 21 LTS. Boot 4.0 brings Spring Framework 7, Jackson 3, Hibernate 7, and modularized test starters.

1. **Jackson 3** has built-in Java time support (no `JavaTimeModule`), checked exceptions replaced with `JacksonException`, and the `tools.jackson` package separates cleanly from Jackson 2. Relevant for a service that serialises every domain event.
2. **Modularized test starters** (`spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`) make the test pyramid's dependencies explicit.
3. **Spring Modulith 2.0** is the Boot 4-native line.

Java 21 is the established production LTS. No language feature in the codebase needs anything past 21.

## ADR-014: Spring Modulith for boundary enforcement

Context boundaries are enforced by Spring Modulith. `ApplicationModules.of(LendingApplication.class).verify()` runs on every build and fails on:

1. **Cycles** between modules.
2. **Cross-module imports** that bypass a published interface.
3. **`allowedDependencies` drift** - undeclared cross-module reaches fail.
4. **Shared-kernel containment** - `common` (OPEN) is verified not to depend on `loan` or `payment`.

A second test generates PlantUML + AsciiDoc module diagrams to `target/spring-modulith-docs/`.

**Why not ArchUnit?** ArchUnit can encode the same rules as package-name string matching but isn't DDD-aware. Modulith subsumes those checks with framework-native annotations (`@ApplicationModule`, `@NamedInterface`), generates diagrams, and ships an actuator endpoint for the module graph.

**Why not Maven multi-module?** Stronger enforcement (separate JARs, compile-time isolation) at the cost of a heavier project layout. Left as the production extension. Modulith is the right point on the curve for a single-process modular monolith.

## ADR-015: `spring.jpa.open-in-view=false`

Boot defaults to `true`, keeping a Hibernate session open for the entire request. This lets view rendering trigger lazy-load queries outside the application layer's transactional boundary. We disable it so the `@Transactional` annotations are the only place DB calls happen.
