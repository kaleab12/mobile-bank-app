# Mobile Bank App (backend)

A customer-only mobile banking backend, similar in scope to apps like the CBE mobile banking app.
Customers register with an email verification code, log in, view their account, transfer money
inside the bank and to other banks, and see their transaction history. There is no admin or staff
part in this system.

> Portfolio project built phase by phase. Every phase lives on its own branch and is merged
> into `main` after testing. All customers, banks and money in the demo are fake.

## Tech stack

Java, Spring Boot, Spring Security, JWT (JJWT), Spring Data JPA, PostgreSQL, Spring Mail, Lombok, Maven.

## Design idea

- `main_bank` is the core bank record (account number, email, phone, balance). The bank creates it
  at the branch. In this demo it is filled by `docs/seed-dev.sql`.
- `mobile_bank` stores only login data and links to `main_bank`. The balance exists in one
  place only, so the app and the bank never disagree.
- A customer can only reach their own data, because the account always comes from the signed token,
  never from the request.
- Other banks are reached through an `InterbankGateway` interface. In this demo a fake
  implementation reads `fake_*` tables (`docs/seed-fake-gateways.sql`), so a real provider can
  replace it later without changing the app logic.

## Phases

| Phase | Content                                                        | Status |
|---|----------------------------------------------------------------|---|
| 1 | Entities, JWT security, login, account info                    | done |
| 2 | OTP service and two-step signup                                | done |
| 3 | Transaction history with paging and filters                    | done |
| 4 | Transfer inside the bank (locking, idempotency, limits)        | done |
| 5 | Account lockout and login rate limiting                        | done |
| 6 | Email OTP sender (Mailtrap) and async delivery                 | done |
| 7 | Send to another bank (dev gateway, fees, pending and reversal) | done |
| 8 | Airtime (fake gateway)                                         | planned |
| 9 | Beneficiaries, change and forgot password                      | planned |
| 10 | Unit and integration tests, Flyway, Swagger,Postman            | planned |

## Run it locally

1. Install Java, Maven and PostgreSQL.
2. Create the database: `CREATE DATABASE mobilebank;`
3. Copy `src/main/resources/secrets.properties.example` to `secrets.properties` in the same folder,
   and put your database password and your own JWT key (`openssl rand -base64 32`).
   This file is ignored by git.
4. Start the app. Hibernate creates the tables on the first start.
5. Load the dev customers with `docs/seed-dev.sql` and the dev banks with
   `docs/seed-dev-gateways.sql`.

The API listens on `http://localhost:8081`.

### Email codes (optional)

By default the verification code is printed in the console. To send real emails to a test inbox,
create a free Mailtrap account, then add to `secrets.properties`:

    spring.mail.username=your_mailtrap_username
    spring.mail.password=your_mailtrap_password
    app.otp.sender=email

Emails go to Mailtrap's dev inbox, never to real people.

## Endpoints

| Method | Path | Access |
|---|---|---|
| GET | `/api/home` | public |
| POST | `/api/auth/signup/request-code` | public |
| POST | `/api/auth/signup/verify` | public |
| POST | `/api/auth/resend-code` | public |
| POST | `/api/auth/login` | public |
| GET | `/api/account/info` | token |
| GET | `/api/account/transactions` | token |
| POST | `/api/account/transfer` (header `Idempotency-Key`) | token |
| GET | `/api/account/interbank/banks` | token |
| GET | `/api/account/interbank/lookup?bankCode=&account=` | token |
| POST | `/api/account/interbank/transfer` (header `Idempotency-Key`) | token |

Send the token as `Authorization: Bearer <token>`.

## Interbank transfers

A transfer to another bank takes 3 steps, so a slow or failing outside system never holds a
database lock or loses money:

1. Check the rules and take amount plus fee from the customer, saved as `PENDING`.
2. Call the other bank (no database transaction open).
3. `SUCCESS` keeps the debit. `FAILED` gives the money back (`REVERSED` plus a `REVERSAL` row).
   No answer stays `PENDING`, and a scheduled job asks again until it is resolved.

Fee: 5 birr up to 1,000, 10 birr above 1,000 up to 10,000, 15 birr above 10,000.

## Security notes

- Passwords and verification codes are stored as BCrypt hashes.
- The JWT secret, the database password and the mail login live in `secrets.properties`,
  which is never committed.
- Verification emails are sent after the database commit, on a separate bounded thread pool.
- Transfers lock both accounts in a fixed order, check an idempotency key, and are saved in one
  database transaction with two history rows.
- Login is protected by account lockout (5 failed attempts lock the account for 15 minutes) and an
  in-memory rate limiter. **The rate limiter and the pending-transfer job work for a single server
  instance only.** With several instances, use a gateway or Redis and a shared job lock, and
  configure trusted proxy addresses.

## Roadmap

See the phase table above. Planned later: transaction PIN, refresh tokens and a mobile front end.

## License

All rights reserved. The code is published for portfolio review.