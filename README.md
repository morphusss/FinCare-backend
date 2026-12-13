# FinCare Backend

## 1. Project Overview

FinCare Backend is a Spring Boot REST API backend for a multi-currency banking simulator built with pure JDBC, PostgreSQL, and stateless JWT authentication. It provides core banking capabilities including user management, multi-currency accounts, atomic transfers and deposits, saved beneficiaries, and audit logging.

## 2. How to Run

### Prerequisites
- **JDK 21**
- **Maven**
- **PostgreSQL** (`org.postgresql:postgresql` runtime driver and `jdbc:postgresql://...` datasource)

### Setup & Run Steps

1. **Create the PostgreSQL database and configure properties**
   Create a PostgreSQL database (for example, `fincare`) and initialize the schema using `init.sql`:
   ```bash
   createdb fincare
   psql -d fincare -f init.sql
   ```
   Update `src/main/resources/application.properties` with your database connection details (`spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`) and JWT signing key (`jwt.secret`):
   ```properties
   spring.datasource.url=jdbc:postgresql://localhost:5432/fincare?stringtype=unspecified
   spring.datasource.username=your_username
   spring.datasource.password=your_password
   jwt.secret=your_base64_or_hs256_secret_key
   ```

2. **Run tests**
   ```bash
   mvn test
   ```

3. **Start the server**
   ```bash
   mvn spring-boot:run
   ```

## 3. Available API Endpoints

Obtain a JWT token by calling `POST /api/auth/login` with valid credentials.
Include the returned token in all protected requests using the `Authorization: Bearer <token>` HTTP header.

| Method | Endpoint | Access | Request Body / Params | Description |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | `UserDto.RegisterRequest` | Register a new user account. |
| `POST` | `/api/auth/login` | Public | `UserDto.LoginRequest` | Authenticate user credentials and return a JWT token. |
| `GET` | `/api/users/me` | Authenticated | `-` | Get the profile of the currently authenticated user. |
| `GET` | `/api/users/{id}` | ADMIN | Path: `id` | Get a user's details by ID. |
| `GET` | `/api/users` | ADMIN | `-` | List all registered users. |
| `PUT` | `/api/users/me` | Authenticated | `UserDto.UpdateRequest` | Partially update the profile of the currently authenticated user. |
| `PUT` | `/api/users/{id}` | ADMIN | Path: `id`; Body: `UserDto.UpdateRequest` | Partially update a user's profile by ID. |
| `GET` | `/api/users/status/pending` | ADMIN | `-` | List all users with `PENDING` status awaiting approval. |
| `PATCH` | `/api/users/{id}/role` | ADMIN | Path: `id`; Query: `role` (`ADMIN` or `CUSTOMER`) | Update a user's role by ID. |
| `PATCH` | `/api/users/{id}/activate` | ADMIN | Path: `id` | Activate a user account by ID. |
| `PATCH` | `/api/users/{id}/deactivate` | ADMIN | Path: `id` | Deactivate a user account by ID. |
| `POST` | `/api/accounts` | Authenticated | `AccountDto.CreateAccountRequest` | Create a new multi-currency account for the authenticated user. |
| `GET` | `/api/accounts` | Authenticated | `-` | List all accounts owned by the authenticated user. |
| `GET` | `/api/accounts/{accountId}` | Authenticated | Path: `accountId` | Get details of a specific account owned by the authenticated user. |
| `PATCH` | `/api/accounts/{accountId}/close` | Authenticated | Path: `accountId` | Close an account owned by the authenticated user. |
| `PATCH` | `/api/accounts/{accountId}/activate` | ADMIN | Path: `accountId` | Activate an account by ID. |
| `PATCH` | `/api/accounts/{accountId}/freeze` | ADMIN | Path: `accountId` | Freeze an account by ID. |
| `POST` | `/api/transfers` | Authenticated | `TransferDto.TransferRequest` | Execute an atomic transfer between accounts. |
| `POST` | `/api/transfers/deposit` | Authenticated | Query: `adminAccountId`; Body: `TransferDto.DepositRequest` | Deposit funds into an account via an admin account. |
| `GET` | `/api/transfers/account/{accountId}` | Authenticated | Path: `accountId` | Get the transfer history for a specific account. |
| `GET` | `/api/transfers/account/{accountId}/with/{counterpartyAccountId}` | Authenticated | Path: `accountId`, `counterpartyAccountId` | Get transfer history between two specific accounts. |
| `POST` | `/api/beneficiaries` | Authenticated | `BeneficiaryDto.CreateBeneficiaryRequest` | Save a new beneficiary for the authenticated user. |
| `GET` | `/api/beneficiaries` | Authenticated | `-` | List all saved beneficiaries for the authenticated user. |
| `PUT` | `/api/beneficiaries/{beneficiaryId}` | Authenticated | Path: `beneficiaryId`; Body: `BeneficiaryDto.UpdateBeneficiaryRequest` | Update an existing saved beneficiary. |
| `DELETE` | `/api/beneficiaries/{beneficiaryId}` | Authenticated | Path: `beneficiaryId` | Delete a saved beneficiary by ID. |
| `GET` | `/api/audits/me` | Authenticated | Query: `page` (default `0`), `size` (default `20`) | Get paginated audit logs for the authenticated user. |
| `GET` | `/api/audits` | ADMIN | Query: `page` (default `0`), `size` (default `20`) | Get all paginated audit logs across the system. |
| `GET` | `/api/audits/user/{userId}` | ADMIN | Path: `userId`; Query: `page` (default `0`), `size` (default `20`) | Get paginated audit logs for a specific user. |
| `GET` | `/api/audits/{id}` | ADMIN | Path: `id` | Get a single audit log entry by ID. |
