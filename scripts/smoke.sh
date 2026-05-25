#!/usr/bin/env bash
# End-to-end smoke test against a running Lending Service.
#
# Usage:
#   ./scripts/smoke.sh                       # run all suites against http://localhost:8080
#   ./scripts/smoke.sh lifecycle             # run a single suite
#   ./scripts/smoke.sh --verbose             # print every response body
#   BASE_URL=http://staging:8080 ./scripts/smoke.sh
#
# Suites: lifecycle, idempotency, errors
# Exit code: 0 if every assertion passes, 1 if any fails.
# Dependencies: curl, jq, uuidgen.

set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
VERBOSE_FLAG=""
SUITE=""

for arg in "$@"; do
  case "$arg" in
    --verbose) VERBOSE_FLAG="--verbose" ;;
    lifecycle|idempotency|errors) SUITE="$arg" ;;
  esac
done

SUITES=("lifecycle" "idempotency" "errors")
[[ -n "$SUITE" ]] && SUITES=("$SUITE")

FAILED=0
for suite in "${SUITES[@]}"; do
  if ! bash "$SCRIPT_DIR/smoke-${suite}.sh" $VERBOSE_FLAG; then
    FAILED=1
  fi
done

exit $FAILED
