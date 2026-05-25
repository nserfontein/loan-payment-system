#!/usr/bin/env bash
# Shared utilities for smoke test suites. Source this, don't run it directly.

BASE_URL="${BASE_URL:-http://localhost:8080}"
VERBOSE="${VERBOSE:-0}"

for cmd in curl jq uuidgen; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "$cmd is required (brew install $cmd / apt install $cmd)" >&2
    exit 2
  fi
done

if [[ -t 1 ]]; then
  GREEN=$'\033[32m'; RED=$'\033[31m'; DIM=$'\033[2m'; BOLD=$'\033[1m'; RESET=$'\033[0m'
else
  GREEN=""; RED=""; DIM=""; BOLD=""; RESET=""
fi

PASS=0
FAIL=0
FAILURES=()

http_call() {
  local desc="$1" expected="$2" method="$3" path="$4" body="${5:-}"
  shift 5 2>/dev/null || shift 4
  local args=(-sS -o /tmp/lending-smoke-body -w '%{http_code}' -X "$method" "$BASE_URL$path")
  [[ -n "$body" ]] && args+=(-H 'Content-Type: application/json' -d "$body")
  args+=("$@")
  HTTP_STATUS=$(curl "${args[@]}")
  HTTP_BODY=$(cat /tmp/lending-smoke-body)
  if [[ "$HTTP_STATUS" == "$expected" ]]; then
    PASS=$((PASS + 1))
    printf "%s[PASS]%s %s %s -> %s  (%s)\n" "$GREEN" "$RESET" "$method" "$path" "$HTTP_STATUS" "$desc"
  else
    FAIL=$((FAIL + 1))
    FAILURES+=("$desc (expected $expected, got $HTTP_STATUS)")
    printf "%s[FAIL]%s %s %s -> %s (expected %s)  (%s)\n%s\n" \
      "$RED" "$RESET" "$method" "$path" "$HTTP_STATUS" "$expected" "$desc" "$HTTP_BODY"
  fi
  [[ "$VERBOSE" == 1 && -n "$HTTP_BODY" ]] && printf "%s       %s%s\n" "$DIM" "$HTTP_BODY" "$RESET"
}

expect_json() {
  local desc="$1" jq_expr="$2" expected="$3"
  local actual
  actual=$(jq -r "$jq_expr" <<<"$HTTP_BODY" 2>/dev/null || echo "<jq-error>")
  if [[ "$actual" == "$expected" ]]; then
    PASS=$((PASS + 1))
    printf "       %s%s = %s%s\n" "$DIM" "$jq_expr" "$actual" "$RESET"
  else
    FAIL=$((FAIL + 1))
    FAILURES+=("$desc: $jq_expr expected '$expected', got '$actual'")
    printf "%s       [FAIL] %s expected '%s', got '%s'%s\n" "$RED" "$jq_expr" "$expected" "$actual" "$RESET"
  fi
}

idempotent_post() {
  local desc="$1" expected_status="$2" expected_replay="$3" key="$4" body="$5"
  local raw status replay
  raw=$(curl -sSi -X POST "$BASE_URL/payments" \
    -H 'Content-Type: application/json' \
    -H "Idempotency-Key: $key" \
    -d "$body")
  status=$(printf "%s" "$raw" | awk 'NR==1 {print $2; exit}')
  replay=$(printf "%s" "$raw" | awk -F': *' 'tolower($1)=="x-idempotent-replay" {print $2; exit}' | tr -d '\r\n')
  HTTP_BODY=$(printf "%s" "$raw" | awk 'BEGIN{body=0} /^\r?$/{body=1; next} body{print}')
  if [[ "$status" == "$expected_status" ]]; then
    PASS=$((PASS + 1))
    printf "%s[PASS]%s POST /payments [Idempotency-Key=%s...] -> %s  (%s)\n" \
      "$GREEN" "$RESET" "${key:0:8}" "$status" "$desc"
  else
    FAIL=$((FAIL + 1))
    FAILURES+=("$desc: status expected $expected_status, got $status")
    printf "%s[FAIL]%s POST /payments [Idempotency-Key=%s...] -> %s (expected %s)  (%s)\n%s\n" \
      "$RED" "$RESET" "${key:0:8}" "$status" "$expected_status" "$desc" "$HTTP_BODY"
  fi
  if [[ "$expected_replay" != "any" ]]; then
    if [[ "$replay" == "$expected_replay" ]]; then
      PASS=$((PASS + 1))
      printf "       %sX-Idempotent-Replay = %s%s\n" "$DIM" "$replay" "$RESET"
    else
      FAIL=$((FAIL + 1))
      FAILURES+=("$desc: X-Idempotent-Replay expected '$expected_replay', got '$replay'")
      printf "%s       [FAIL] X-Idempotent-Replay expected '%s', got '%s'%s\n" \
        "$RED" "$expected_replay" "$replay" "$RESET"
    fi
  fi
  [[ "$VERBOSE" == 1 ]] && printf "%s       %s%s\n" "$DIM" "$HTTP_BODY" "$RESET"
}

heading() { printf "\n%s== %s ==%s\n" "$BOLD" "$1" "$RESET"; }

preflight() {
  printf "Smoke-testing %s\n" "$BASE_URL"
  if ! curl -sSf "$BASE_URL/actuator/health" >/dev/null 2>&1; then
    printf "%s[FAIL]%s %s/actuator/health is not reachable. Start the service with \`./mvnw spring-boot:run\`.%s\n" \
      "$RED" "$RESET" "$BASE_URL" "$RESET" >&2
    exit 1
  fi
}

summary() {
  heading "Summary"
  local total=$((PASS + FAIL))
  printf "Assertions: %d / %d passed\n" "$PASS" "$total"
  if (( FAIL > 0 )); then
    printf "\n%sFailures:%s\n" "$RED" "$RESET"
    for f in "${FAILURES[@]}"; do printf "  - %s\n" "$f"; done
    exit 1
  fi
  printf "%sAll smoke assertions passed.%s\n" "$GREEN" "$RESET"
}

create_loan() {
  local amount="$1" currency="${2:-ZAR}" term="${3:-6}"
  http_call "Create loan (${amount} ${currency})" 201 POST /loans \
    "{\"loanAmount\": {\"amount\": $amount, \"currency\": \"$currency\"}, \"termMonths\": $term}"
  LAST_LOAN_ID=$(jq -r '.loanId' <<<"$HTTP_BODY")
}
