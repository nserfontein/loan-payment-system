#!/usr/bin/env bash
# Error matrix: settled loan, overpayment, currency mismatch, not found, validation.
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
source "$SCRIPT_DIR/_smoke-lib.sh"
[[ "${1:-}" == "--verbose" ]] && VERBOSE=1
preflight

heading "Error matrix"

# Create and settle a loan for the settled-loan test
create_loan 100.00
SETTLED_LOAN_ID="$LAST_LOAN_ID"
http_call "Settle loan" 201 POST /payments \
  "{\"loanId\": \"$SETTLED_LOAN_ID\", \"tender\": {\"amount\": 100.00, \"currency\": \"ZAR\"}}"

http_call "Payment on settled loan -> 409" 409 POST /payments \
  "{\"loanId\": \"$SETTLED_LOAN_ID\", \"tender\": {\"amount\": 1.00, \"currency\": \"ZAR\"}}"
expect_json "Settled-loan problem title" '.title' 'Loan Already Settled'

create_loan 100.00
OVER_LOAN_ID="$LAST_LOAN_ID"
http_call "Overpayment -> 409" 409 POST /payments \
  "{\"loanId\": \"$OVER_LOAN_ID\", \"tender\": {\"amount\": 100.01, \"currency\": \"ZAR\"}}"
expect_json "Overpayment problem title" '.title' 'Overpayment'

http_call "Currency mismatch -> 422" 422 POST /payments \
  "{\"loanId\": \"$OVER_LOAN_ID\", \"tender\": {\"amount\": 50.00, \"currency\": \"USD\"}}"
expect_json "Currency-mismatch problem title" '.title' 'Currency Mismatch'

http_call "Unknown loan -> 404" 404 GET "/loans/00000000-0000-0000-0000-000000000000"
expect_json "Loan-not-found problem title" '.title' 'Loan Not Found'

http_call "Invalid loan body -> 400" 400 POST /loans \
  '{"loanAmount": {"amount": 0, "currency": "ZAR"}, "termMonths": 0}'
expect_json "Validation problem title" '.title' 'Validation Failed'

http_call "Idempotency-Key longer than 64 chars -> 400" 400 POST /payments \
  "{\"loanId\": \"$OVER_LOAN_ID\", \"tender\": {\"amount\": 1.00, \"currency\": \"ZAR\"}}" \
  -H "Idempotency-Key: $(printf 'x%.0s' {1..65})"
expect_json "Oversize-key problem title" '.title' 'Validation Failed'

summary
