#!/usr/bin/env bash
set -u

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

BASE_URL="http://localhost:8080"
TS=$(date +%s)
ALICE_EMAIL="alice_${TS}@fincare.com"
BOB_EMAIL="bob_${TS}@fincare.com"
TEST_PASS="Password123!"

PASS_COUNT=0
FAIL_COUNT=0
RESULTS=()

reset_db() {
  echo "Resetting database via Docker Compose..."
  docker compose -f "${PROJECT_ROOT}/docker-compose.yaml" down -v
  docker compose -f "${PROJECT_ROOT}/docker-compose.yaml" up -d

  until docker compose -f "${PROJECT_ROOT}/docker-compose.yaml" exec -T postgres pg_isready -U postgres >/dev/null 2>&1; do
    sleep 1
  done
  echo "Database ready (init.sql applied)."
}

record_result() {
  local status="$1"
  local name="$2"
  local detail="$3"
  if [ "$status" = "PASS" ]; then
    PASS_COUNT=$((PASS_COUNT + 1))
    RESULTS+=("[PASS] $name -> $detail")
  else
    FAIL_COUNT=$((FAIL_COUNT + 1))
    RESULTS+=("[FAIL] $name -> $detail")
  fi
}

json_get() {
  python3 -c "import sys, json; data = json.load(sys.stdin); print($1)" 2>/dev/null
}

request() {
  local method="$1"
  local path="$2"
  local token="$3"
  local body="$4"

  if [ -n "$token" ] && [ -n "$body" ]; then
    curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${path}" \
      -H "Content-Type: application/json" \
      -H "Authorization: Bearer ${token}" \
      -d "$body"
  elif [ -n "$token" ]; then
    curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${path}" \
      -H "Authorization: Bearer ${token}"
  elif [ -n "$body" ]; then
    curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${path}" \
      -H "Content-Type: application/json" \
      -d "$body"
  else
    curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${path}"
  fi
}

check_status() {
  local step_name="$1"
  local expected_regex="$2"
  local res="$3"
  local code body
  code=$(echo "$res" | tail -n1)
  body=$(echo "$res" | sed '$d')
  if [[ "$code" =~ $expected_regex ]]; then
    record_result "PASS" "$step_name" "HTTP $code"
  else
    record_result "FAIL" "$step_name" "HTTP $code | $body"
  fi
}

echo "=== FinCare Full Endpoint Smoke Test (${BASE_URL}) ==="

reset_db

# --- AUTH & USER ENDPOINTS ---

# 1. Admin Login
RES=$(request "POST" "/api/auth/login" "" '{"email":"admin@fincare.com","password":"admin123"}')
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
ADMIN_TOKEN=$(echo "$BODY" | json_get "data.get('token') or data.get('accessToken') or ''")
if [ "$CODE" = "200" ] && [ -n "$ADMIN_TOKEN" ]; then
  record_result "PASS" "1. POST /api/auth/login (Admin)" "HTTP $CODE"
else
  record_result "FAIL" "1. POST /api/auth/login (Admin)" "HTTP $CODE | $BODY"
fi

# 2. Register Alice & Bob
RES=$(request "POST" "/api/auth/register" "" "{\"email\":\"${ALICE_EMAIL}\",\"password\":\"${TEST_PASS}\",\"firstName\":\"Alice\",\"lastName\":\"Tester\"}")
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
ALICE_ID=$(echo "$BODY" | json_get "data.get('id') or data.get('user', {}).get('id') or ''")
if [[ "$CODE" =~ ^20[01]$ ]] && [ -n "$ALICE_ID" ]; then
  record_result "PASS" "2a. POST /api/auth/register (Alice)" "HTTP $CODE (id=$ALICE_ID)"
else
  record_result "FAIL" "2a. POST /api/auth/register (Alice)" "HTTP $CODE | $BODY"
fi

RES=$(request "POST" "/api/auth/register" "" "{\"email\":\"${BOB_EMAIL}\",\"password\":\"${TEST_PASS}\",\"firstName\":\"Bob\",\"lastName\":\"Tester\"}")
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
BOB_ID=$(echo "$BODY" | json_get "data.get('id') or data.get('user', {}).get('id') or ''")
if [[ "$CODE" =~ ^20[01]$ ]] && [ -n "$BOB_ID" ]; then
  record_result "PASS" "2b. POST /api/auth/register (Bob)" "HTTP $CODE (id=$BOB_ID)"
else
  record_result "FAIL" "2b. POST /api/auth/register (Bob)" "HTTP $CODE | $BODY"
fi

# 3. Admin User Lookups
RES=$(request "GET" "/api/users" "$ADMIN_TOKEN" "")
check_status "3. GET /api/users (Admin list)" "^200$" "$RES"

RES=$(request "GET" "/api/users/${ALICE_ID}" "$ADMIN_TOKEN" "")
check_status "4. GET /api/users/{id} (Admin lookup)" "^200$" "$RES"

# 4. Activate Alice & Bob
RES=$(request "PATCH" "/api/users/${ALICE_ID}/activate" "$ADMIN_TOKEN" "")
check_status "5a. PATCH /api/users/{id}/activate (Alice)" "^200$" "$RES"

RES=$(request "PATCH" "/api/users/${BOB_ID}/activate" "$ADMIN_TOKEN" "")
check_status "5b. PATCH /api/users/{id}/activate (Bob)" "^200$" "$RES"

# 5. Customer Logins & Profile
RES=$(request "POST" "/api/auth/login" "" "{\"email\":\"${ALICE_EMAIL}\",\"password\":\"${TEST_PASS}\"}")
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
ALICE_TOKEN=$(echo "$BODY" | json_get "data.get('token') or data.get('accessToken') or ''")
if [ "$CODE" = "200" ] && [ -n "$ALICE_TOKEN" ]; then
  record_result "PASS" "6a. POST /api/auth/login (Alice)" "HTTP $CODE"
else
  record_result "FAIL" "6a. POST /api/auth/login (Alice)" "HTTP $CODE | $BODY"
fi

RES=$(request "POST" "/api/auth/login" "" "{\"email\":\"${BOB_EMAIL}\",\"password\":\"${TEST_PASS}\"}")
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
BOB_TOKEN=$(echo "$BODY" | json_get "data.get('token') or data.get('accessToken') or ''")
if [ "$CODE" = "200" ] && [ -n "$BOB_TOKEN" ]; then
  record_result "PASS" "6b. POST /api/auth/login (Bob)" "HTTP $CODE"
else
  record_result "FAIL" "6b. POST /api/auth/login (Bob)" "HTTP $CODE | $BODY"
fi

RES=$(request "GET" "/api/users/me" "$ALICE_TOKEN" "")
check_status "7. GET /api/users/me (Alice profile)" "^200$" "$RES"

RES=$(request "PUT" "/api/users/me" "$ALICE_TOKEN" '{"firstName":"AliceUpdated","lastName":"Tester"}')
check_status "7b. PUT /api/users/me (Alice self-update)" "^200$" "$RES"

RES=$(request "PUT" "/api/users/${BOB_ID}" "$ADMIN_TOKEN" '{"firstName":"BobUpdated","lastName":"Tester"}')
check_status "7c. PUT /api/users/{id} (Admin update Bob)" "^200$" "$RES"

# --- ACCOUNT ENDPOINTS ---

create_and_maybe_activate_account() {
  local label="$1"
  local user_token="$2"
  local currency="$3"
  local res code body acc_id acc_status

  res=$(request "POST" "/api/accounts" "$user_token" "{\"currency\":\"${currency}\"}")
  code=$(echo "$res" | tail -n1)
  body=$(echo "$res" | sed '$d')
  acc_id=$(echo "$body" | json_get "data.get('id') or ''")
  acc_status=$(echo "$body" | json_get "data.get('status') or ''")

  if [[ "$code" =~ ^20[01]$ ]] && [ -n "$acc_id" ]; then
    record_result "PASS" "$label" "HTTP $code (id=$acc_id, status=$acc_status)"
    if [ "$acc_status" = "PENDING" ]; then
      local act_res
      act_res=$(request "PATCH" "/api/accounts/${acc_id}/activate" "$ADMIN_TOKEN" "")
      check_status "   -> PATCH /api/accounts/${acc_id}/activate" "^200$" "$act_res"
    fi
  else
    record_result "FAIL" "$label" "HTTP $code | $body"
  fi
  echo "$acc_id"
}

ALICE_EUR_ID=$(create_and_maybe_activate_account "8a. POST /api/accounts (Alice EUR)" "$ALICE_TOKEN" "EUR")
ALICE_USD_ID=$(create_and_maybe_activate_account "8b. POST /api/accounts (Alice USD - for freeze)" "$ALICE_TOKEN" "USD")
ALICE_CLOSE_ID=$(create_and_maybe_activate_account "8c. POST /api/accounts (Alice EUR - for close)" "$ALICE_TOKEN" "EUR")
BOB_EUR_ID=$(create_and_maybe_activate_account "8d. POST /api/accounts (Bob EUR)" "$BOB_TOKEN" "EUR")

RES=$(request "GET" "/api/accounts" "$ALICE_TOKEN" "")
check_status "9. GET /api/accounts (Alice accounts)" "^200$" "$RES"

RES=$(request "GET" "/api/accounts/${ALICE_EUR_ID}" "$ALICE_TOKEN" "")
check_status "10. GET /api/accounts/{id} (Alice EUR)" "^200$" "$RES"

# --- TRANSFER & DEPOSIT ENDPOINTS ---

# 11. Deposit from EUR Treasury Account (ID = 1) into Alice's EUR Account
RES=$(request "POST" "/api/transfers/deposit?adminAccountId=1" "$ALICE_TOKEN" "{\"recipientAccountId\":${ALICE_EUR_ID},\"amount\":500.00}")
check_status "11. POST /api/transfers/deposit (500 EUR)" "^20[01]$" "$RES"

# 12. P2P Transfer from Alice EUR -> Bob EUR (uses sourceAmount)
RES=$(request "POST" "/api/transfers" "$ALICE_TOKEN" "{\"senderAccountId\":${ALICE_EUR_ID},\"recipientAccountId\":${BOB_EUR_ID},\"sourceAmount\":100.00,\"referenceMessage\":\"Lunch split\"}")
check_status "12. POST /api/transfers (Alice -> Bob 100 EUR)" "^20[01]$" "$RES"

# 13. Account Transfer History & Counterparty Chat History
RES=$(request "GET" "/api/transfers/account/${ALICE_EUR_ID}" "$ALICE_TOKEN" "")
check_status "13. GET /api/transfers/account/{id}" "^200$" "$RES"

RES=$(request "GET" "/api/transfers/account/${ALICE_EUR_ID}/with/${BOB_EUR_ID}" "$ALICE_TOKEN" "")
check_status "14. GET /api/transfers/account/{id}/with/{counterpartyId}" "^200$" "$RES"

# --- BENEFICIARY ENDPOINTS ---

# 15. Add Beneficiary (uses targetAccountId)
RES=$(request "POST" "/api/beneficiaries" "$ALICE_TOKEN" "{\"targetAccountId\":${BOB_EUR_ID},\"nickname\":\"Bob EUR\"}")
CODE=$(echo "$RES" | tail -n1)
BODY=$(echo "$RES" | sed '$d')
BEN_ID=$(echo "$BODY" | json_get "data.get('id') or ''")
if [[ "$CODE" =~ ^20[01]$ ]] && [ -n "$BEN_ID" ]; then
  record_result "PASS" "15. POST /api/beneficiaries" "HTTP $CODE (id=$BEN_ID)"
else
  record_result "FAIL" "15. POST /api/beneficiaries" "HTTP $CODE | $BODY"
fi

# 16. List Beneficiaries
RES=$(request "GET" "/api/beneficiaries" "$ALICE_TOKEN" "")
check_status "16. GET /api/beneficiaries" "^200$" "$RES"

# 17. Update & Delete Beneficiary
if [ -n "$BEN_ID" ]; then
  RES=$(request "PUT" "/api/beneficiaries/${BEN_ID}" "$ALICE_TOKEN" '{"nickname":"Bob Main EUR"}')
  check_status "17a. PUT /api/beneficiaries/{id}" "^200$" "$RES"

  RES=$(request "DELETE" "/api/beneficiaries/${BEN_ID}" "$ALICE_TOKEN" "")
  check_status "17b. DELETE /api/beneficiaries/{id}" "^20[04]$" "$RES"
fi

# --- ACCOUNT FREEZE / CLOSE & USER ROLE / DEACTIVATE ---

RES=$(request "PATCH" "/api/accounts/${ALICE_USD_ID}/freeze" "$ADMIN_TOKEN" "")
check_status "18. PATCH /api/accounts/{id}/freeze (Admin)" "^200$" "$RES"

RES=$(request "PATCH" "/api/accounts/${ALICE_CLOSE_ID}/close" "$ALICE_TOKEN" "")
check_status "19. PATCH /api/accounts/{id}/close (Customer)" "^200$" "$RES"

RES=$(request "PATCH" "/api/users/${BOB_ID}/role?role=ADMIN" "$ADMIN_TOKEN" "")
check_status "19b. PATCH /api/users/{id}/role (Admin promote Bob)" "^200$" "$RES"

RES=$(request "PATCH" "/api/users/${BOB_ID}/role?role=CUSTOMER" "$ADMIN_TOKEN" "")
check_status "19c. PATCH /api/users/{id}/role (Admin demote Bob)" "^200$" "$RES"

RES=$(request "PATCH" "/api/users/${BOB_ID}/deactivate" "$ADMIN_TOKEN" "")
check_status "20. PATCH /api/users/{id}/deactivate (Admin)" "^200$" "$RES"

# --- AUDIT LOGS ---

RES=$(request "GET" "/api/audits" "$ADMIN_TOKEN" "")
check_status "21. GET /api/audits (Admin)" "^200$" "$RES"

echo ""
echo "=== Full Endpoint Test Summary ==="
for line in "${RESULTS[@]}"; do
  echo "$line"
done
echo "---------------------------------"
echo "Passed: ${PASS_COUNT} | Failed: ${FAIL_COUNT}"

reset_db

[ "$FAIL_COUNT" -eq 0 ]