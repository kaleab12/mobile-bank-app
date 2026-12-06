# Mobile Bank App (backend)

A customer-only mobile banking backend, similar in scope to apps like the CBE mobile banking app.
Customers log in and view their own account. There is no admin or staff part in this system.

> Portfolio project built phase by phase. Every phase lives on its own branch and is merged
> into `main` through a pull request after testing. All customers and money in the demo are fake.

## Tech stack

Java, Spring Boot, Spring Security, JWT (JJWT), Spring Data JPA, PostgreSQL, Lombok, Maven.

## Design idea

- `main_bank` is the core bank record (account number, email, phone, balance). The bank creates it
  at the branch. In this demo it is filled by `docs/seed-dev.sql`.
- `mobile_bank` stores only login data and links to `main_bank`. The balance exists in one
  place only.
- A customer can only reach their own data, because the account always comes from the signed token.

## Phases

| Phase | Content | Status |
|---|---|--------|
| 1 | Entities, JWT security, login, account info | done   |
| 2 | Email OTP service, two-step signup | done   |
| 3 | Transaction history | done   |
| 4 | Transfer inside the bank | done   |
| 5 | Account lockout and rate limiting | done   |
| GET | `/api/account/transactions` | token  |
| POST | `/api/account/transfer` (header `Idempotency-Key`) | token  |

## Run it locally

1. Install Java, Maven and PostgreSQL.
2. Create the database: `CREATE DATABASE mobilebank;`
3. Copy `src/main/resources/secrets.properties.example` to `secrets.properties` in the same folder,
   and put your database password and your own JWT key (`openssl rand -base64 32`).
   This file is ignored by git.
4. Start the app. Hibernate creates the tables on the first start.
5. Load the fake customers with `docs/seed-dev.sql`.

The API listens on `http://localhost:8081`.

## Endpoints (Phase 1)
| Method | Path | Access |
|--------|---|---|
| GET    | `/api/home` | public |
| POST   | `/api/auth/signup/request-code` | public |
| POST   | `/api/auth/signup/verify` | public |
| POST   | `/api/auth/resend-code` | public |
| POST   | `/api/auth/login` | public |
| GET    | `/api/account/info` | token |
| GET    |`/api/account/transactions`|token|

Send the token as `Authorization: Bearer <token>`.

## Security notes

- Passwords are stored as BCrypt hashes.
- The JWT secret and the database password live in `secrets.properties`, which is never committed.
- Login is protected by account lockout (5 failed attempts lock the account for 15 minutes) and an
    in-memory rate limiter. **The rate limiter works for a single server instance only.** Behind a load
    balancer or with several instances, use a gateway or Redis, and configure trusted proxy addresses.

## License

All rights reserved. The code is published for portfolio review.