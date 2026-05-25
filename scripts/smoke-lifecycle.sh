#!/usr/bin/env bash
# Happy path: create a loan, apply partial payments, settle it.
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
source "$SCRIPT_DIR/_smoke-lib.sh"
[[ "${1:-}" == "--verbose" ]] && VERBOSE=1
preflight

heading "Loan lifecycle (1000 ZAR, four 250 ZAR payments)"

create_loan 1000.00
LOAN_ID="$LAST_LOAN_ID"
expect_json "Created loan ACTIVE"          '.status'                'ACTIVE'
expect_json "Created loan balance 1000.00" '.currentBalance.amount' '1000.00'

http_call "Get loan immediately after create" 200 GET "/loans/$LOAN_ID"
expect_json "GET status ACTIVE" '.status' 'ACTIVE'

heading "Three partial payments of 250 ZAR"
for i in 1 2 3; do
  http_call "Partial payment $i" 201 POST /payments \
    "{\"loanId\": \"$LOAN_ID\", \"tender\": {\"amount\": 250.00, \"currency\": \"ZAR\"}}"
  expect_json "Partial $i loanStatus ACTIVE" '.loanStatus' 'ACTIVE'
done

heading "Final 250 ZAR payment settles the loan"
http_call "Final payment" 201 POST /payments \
  "{\"loanId\": \"$LOAN_ID\", \"tender\": {\"amount\": 250.00, \"currency\": \"ZAR\"}}"
expect_json "Final balance 0.00" '.remainingBalance.amount' '0.00'
expect_json "loanStatus SETTLED" '.loanStatus'              'SETTLED'

http_call "Get loan after settlement" 200 GET "/loans/$LOAN_ID"
expect_json "Read-back status SETTLED" '.status'                'SETTLED'
expect_json "Read-back balance 0.00"   '.currentBalance.amount' '0.00'

summary
