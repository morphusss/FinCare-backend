# FinCare Backend API Quick Reference

* **Base URL:** `http://localhost:8080`
* **Content-Type:** `application/json`
* **Authentication Header:** `Authorization: Bearer <jwt_token>` (required on all endpoints except `/api/auth/**`)

---

## Seeded Test Data

* **Admin Credentials:** `admin@fincare.com` / `admin123` (`user_id = 1`, `role = ADMIN`)
* **Treasury Accounts (Deposit Sources):**
  * `id = 1` — `FINCARE-TREASURY-EUR-0001` (`EUR`, balance `1,000,000.00`)
  * `id = 2` — `FINCARE-TREASURY-USD-0002` (`USD`, balance `1,000,000.00`)
  * `id = 3` — `FINCARE-TREASURY-UAH-0003` (`UAH`, balance `1,000,000.00`)

---

## Typical User Onboarding Flow

1. Customer calls `POST /api/auth/register` (account starts in `PENDING` status; login returns `401` until approved).
2. Admin logs in via `POST /api/auth/login` and calls `PATCH /api/users/{id}/activate`.
3. Customer logs in via `POST /api/auth/login` and opens a currency account via `POST /api/accounts` (if `PENDING`, Admin calls `PATCH /api/accounts/{accountId}/activate`).
4. Customer funds their account via `POST /api/transfers/deposit?adminAccountId=<1|2|3>`.

---

## Endpoints

### 1. Authentication (`/api/auth`)

| Method | Path | Access | Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | `{"email":"alice@fincare.com","password":"Password123!","firstName":"Alice","lastName":"Smith"}` | Creates user with `status: PENDING`. |
| `POST` | `/api/auth/login` | Public | `{"email":"alice@fincare.com","password":"Password123!"}` | Returns JWT token (`200`), or `401` if user is `PENDING`. |

---

### 2. Users (`/api/users`)

| Method | Path | Access | Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/users/me` | Customer / Admin | *None* | Returns current authenticated user's profile. |
| `GET` | `/api/users` | Admin | *None* | Lists all registered users. |
| `GET` | `/api/users/{id}` | Admin | *None* | Fetches a user by ID. |
| `PUT` | `/api/users/me` | Customer / Admin | `{"email":"alice.new@fincare.com","password":"NewPassword123!","firstName":"Alice","lastName":"Jones"}` | Partial update of the authenticated user's own profile. Returns `UserResponse`. |
| `PUT` | `/api/users/{id}` | Admin | `{"email":"bob.new@fincare.com","firstName":"Robert"}` | Partial update of any user's profile by ID. Returns `UserResponse`. |
| `GET` | `/api/users/status/pending` | Admin | *None* | Lists all users with `status: PENDING` (approval queue). Returns `List<AdminUserResponse>`. |
| `PATCH` | `/api/users/{id}/role` | Admin | **Query:** `?role=ADMIN` | Updates a user's role. Allowed roles: `ADMIN`, `CUSTOMER`. Returns `AdminUserResponse`. |
| `PATCH` | `/api/users/{id}/activate` | Admin | *None* | Sets user status to `ACTIVE`. |
| `PATCH` | `/api/users/{id}/deactivate` | Admin | *None* | Sets user status to `SUSPENDED`. |

---

### 3. Accounts (`/api/accounts`)

| Method | Path | Access | Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/accounts` | Customer / Admin | `{"currency":"EUR"}` | Allowed currencies: `EUR`, `USD`, `UAH`. |
| `GET` | `/api/accounts` | Customer / Admin | *None* | Lists all accounts owned by the authenticated user. |
| `GET` | `/api/accounts/{accountId}` | Customer / Admin | *None* | Fetches account details by ID. |
| `PATCH` | `/api/accounts/{accountId}/close` | Customer / Admin | *None* | Closes the user's own account. |
| `PATCH` | `/api/accounts/{accountId}/activate` | Admin | *None* | Activates a `PENDING` account. |
| `PATCH` | `/api/accounts/{accountId}/freeze` | Admin | *None* | Freezes an account (`FROZEN`). |

---

### 4. Transfers & Deposits (`/api/transfers`)

| Method | Path | Access | Query / Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/transfers/deposit` | Customer | **Query:** `?adminAccountId=1`<br>**Body:** `{"recipientAccountId":4,"amount":500.00}` | Authenticated as the **customer**. Uses `amount` (must be > 0). Match `adminAccountId` (`1`=EUR, `2`=USD, `3`=UAH). |
| `POST` | `/api/transfers` | Customer | `{"senderAccountId":4,"recipientAccountId":5,"sourceAmount":100.00,"referenceMessage":"Lunch split"}` | Uses **`sourceAmount`** (not `amount`). `referenceMessage` is optional. |
| `GET` | `/api/transfers/account/{accountId}` | Customer | *None* | Full transfer/deposit history for an account. |
| `GET` | `/api/transfers/account/{accountId}/with/{counterpartyAccountId}` | Customer | *None* | Transfer history between two specific accounts (chat view). |

---

### 5. Beneficiaries (`/api/beneficiaries`)

| Method | Path | Access | Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/beneficiaries` | Customer | `{"targetAccountId":5,"nickname":"Bob EUR"}` | Uses **`targetAccountId`** (not `recipientAccountId`). |
| `GET` | `/api/beneficiaries` | Customer | *None* | Lists saved beneficiaries for the authenticated user. |
| `PUT` | `/api/beneficiaries/{beneficiaryId}` | Customer | `{"nickname":"Bob Main EUR"}` | Updates beneficiary nickname. |
| `DELETE` | `/api/beneficiaries/{beneficiaryId}` | Customer | *None* | Deletes beneficiary (`204 No Content`). |

---

### 6. Audit Logs (`/api/audits`)

| Method | Path | Access | Request Body | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/audits` | Admin | *None* | Returns system-wide audit log entries. |