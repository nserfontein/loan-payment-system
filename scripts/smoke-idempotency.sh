#!/usr/bin/env bash
# Idempotency-Key: fresh key, replay, key-body mismatch.
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
source "$SCRIPT_DIR/_smoke-lib.sh"
[[ "${1:-}" == "--verbose" ]] && VERBOSE=1
preflight

heading "Idempotency-Key contract"

create_loan 500.00
LOAN_ID="$LAST_LOAN_ID"
KEY=$(uuidgen)
BODY="{\"loanId\": \"$LOAN_ID\", \"tender\": {\"amount\": 100.00, \"currency\": \"ZAR\"}}"
DIFF_BODY="{\"loanId\": \"$LOAN_ID\", \"tender\": {\"amount\": 250.00, \"currency\": \"ZAR\"}}"

idempotent_post "Fresh idempotent payment" 201 false "$KEY" "$BODY"
idempotent_post "Replay same key + body"   201 true  "$KEY" "$BODY"

http_call "Same key + different body -> 422" 422 POST /payments "$DIFF_BODY" \
  -H "Idempotency-Key: $KEY"
expect_json "422 title"        '.title' 'Idempotency-Key Mismatch'
expect_json "422 problem type" '.type'  'urn:problem-type:idempotency-key-mismatch'

summary
