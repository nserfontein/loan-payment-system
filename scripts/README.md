# Scripts

End-to-end smoke tests for the Lending Service. Each suite is self-contained (creates its own test data) and can run independently.

## Dependencies

`curl`, `jq`, `uuidgen` (all standard on macOS; `apt install curl jq uuid-runtime` on Debian/Ubuntu).

## Usage

Start the service first (`./mvnw spring-boot:run`), then:

```bash
./scripts/smoke.sh                  # run all suites
./scripts/smoke.sh lifecycle        # run a single suite
./scripts/smoke.sh --verbose        # print every response body
BASE_URL=http://staging:8080 ./scripts/smoke.sh
```

## Suites

| Script | What it tests |
|---|---|
| `smoke-lifecycle.sh` | Happy path: create a loan, apply partial payments, settle it, verify read-back |
| `smoke-idempotency.sh` | Idempotency-Key contract: fresh key, replay (same key + body), mismatch (same key + different body -> 422) |
| `smoke-errors.sh` | Error matrix: payment on settled loan (409), overpayment (409), currency mismatch (422), loan not found (404), validation failures (400), oversize idempotency key (400) |

## Files

| File | Purpose |
|---|---|
| `smoke.sh` | Orchestrator: runs all suites or a named one, aggregates exit codes |
| `_smoke-lib.sh` | Shared utilities (`http_call`, `expect_json`, `idempotent_post`, `create_loan`, `preflight`, `summary`). Sourced by each suite, not run directly |
| `smoke-lifecycle.sh` | Lifecycle suite |
| `smoke-idempotency.sh` | Idempotency suite |
| `smoke-errors.sh` | Error matrix suite |
