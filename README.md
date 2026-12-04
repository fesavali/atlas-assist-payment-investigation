# Atlas Assist: Payment Investigation & Support Microservice

Spring Boot 3 / Java 17 service that investigates mock customer payments and creates support cases.
Focus areas: correctness of the investigation rules, tenant isolation, idempotent case creation, and tests.

## Stack

Java 17, Spring Boot 3.3, Spring Web, Spring Data JPA, Jakarta Validation, Flyway, PostgreSQL 16,
springdoc-openapi (Swagger UI), JUnit 5, MockMvc, H2 (tests only).

## Run it

Prerequisites: JDK 17+, Maven 3.9+, Docker.

```bash
# 1. database
docker compose up -d db

# 2. application (http://localhost:8080)
mvn spring-boot:run
```

Or run everything in containers: `docker compose up --build`.

- Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize**, paste a demo token without the `Bearer ` prefix)
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Health: http://localhost:8080/actuator/health

Flyway creates the schema and seeds the mock accounts on startup. Config is read from environment variables
(`DB_URL`, `DB_USER`, `DB_PASSWORD`, `ATLAS_TOKEN_ALPHA`, `ATLAS_TOKEN_BRAVO`, `ATLAS_NOTIFY_FAIL`).

## Run the tests

```bash
mvn test
```

No Docker needed: integration tests run the full Spring context against in-memory H2 in PostgreSQL mode,
using the same Flyway migrations as production.

| Test class | Covers |
|---|---|
| `InvestigationPolicyTest` | Every row of the investigation rules table, including blank tokens and stale tokens on reversed payments |
| `AccountApiIntegrationTest` | 401 handling, masked phone, cross-tenant 404 both ways, input validation |
| `PaymentInvestigationApiIntegrationTest` | All six payment outcomes end to end, same reference meaning different things per tenant, cross-tenant account and payment isolation |
| `SupportCaseApiIntegrationTest` | Create, idempotent replay, changed payload conflict, second key for same investigation, 8-thread concurrent retry (exactly one case, one notification), ineligible investigations, tenant isolation, per-tenant idempotency keys, notification failure, pagination |

## Demo tokens

| Token | Tenant |
|---|---|
| `atlas-demo-token-alpha` | `tenant-alpha` |
| `atlas-demo-token-bravo` | `tenant-bravo` |

Send as `Authorization: Bearer <token>`. The tenant comes only from the token, never from the request body or path.

## Mock data

| Tenant | Account | Reference | Provider result | Expected action |
|---|---|---|---|---|
| alpha | ACC-1001 | REF-1001 | Applied, token available | `RETURN_TOKEN`, no case |
| alpha | ACC-1001 | REF-1002 | Applied, token missing | `CREATE_CASE` (`TOKEN_MISSING_REVIEW`) |
| alpha | ACC-1001 | REF-1003 | Pending | `WAIT`, no case |
| alpha | ACC-1001 | REF-1004 | Reversed (upstream still carries a stale token) | `CREATE_CASE` (`REVERSED_PAYMENT_REVIEW`), token never returned |
| alpha | ACC-1001 | REF-1005 | Provider unavailable | `RETRY_LATER`, never "missing" |
| alpha | ACC-1001 | any other | Not found | `CREATE_CASE` (`MISSING_PAYMENT`) |
| alpha | ACC-1002 | REF-2001 | Applied, token available | `RETURN_TOKEN` |
| bravo | ACC-2001 | REF-1001 | Pending (same reference as alpha, different meaning) | `WAIT` |
| bravo | ACC-2001 | REF-3001 | Applied, token available | `RETURN_TOKEN` |
| bravo | ACC-2002 | REF-3002 | Applied, token missing | `CREATE_CASE` |

The provider is a deterministic in-memory mock. No real customer data and no paid services.

## Sample requests

```bash
TOKEN=atlas-demo-token-alpha

# find an account
curl -s localhost:8080/api/accounts/ACC-1001 -H "Authorization: Bearer $TOKEN"

# investigate a payment (token missing -> case allowed)
curl -s -X POST localhost:8080/api/payment-investigations \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-1001","paymentReference":"REF-1002"}'

# create a case from that investigation (use the investigationId from the response above)
# can test and replay indepotency here
curl -s -i -X POST localhost:8080/api/support-cases \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-0001" \
  -d '{"investigationId":"<investigationId>","notes":"Customer paid at 10:02"}'
# repeat the exact same command: 200 OK, same case, header Idempotent-Replayed: true
# change "notes" but keep the key: 409 IDEMPOTENCY_KEY_REUSED

# retrieve and list
curl -s localhost:8080/api/support-cases/<caseId> -H "Authorization: Bearer $TOKEN"
curl -s "localhost:8080/api/support-cases?page=0&size=20" -H "Authorization: Bearer $TOKEN"
```

To see the notification failure path, start with `ATLAS_NOTIFY_FAIL=true`: cases are still created and show
`"notificationStatus": "FAILED"`.

## API behaviour

| Endpoint | Success | Errors |
|---|---|---|
| `GET /api/accounts/{accountNumber}` | 200 | 400 invalid number, 401, 404 (also for another tenant's account) |
| `POST /api/payment-investigations` | 200 | 400 validation, 401, 404 account |
| `POST /api/support-cases` (needs `Idempotency-Key`) | 201 created, 200 replay | 400, 401, 404 investigation, 409 key reuse / case exists, 422 not eligible |
| `GET /api/support-cases/{id}` | 200 | 401, 404 (also for another tenant's case) |
| `GET /api/support-cases?page&size` | 200, newest first, size 1-100 | 400 pagination, 401 |

Errors are RFC 7807 problem documents with a stable `code` field.

## Design decisions and tradeoffs

- **Tenant isolation**: tenant is resolved once in a filter from the bearer token (constant-time compare) and passed
  explicitly into services. Every repository method takes a tenant id; there is no unscoped lookup by account number,
  investigation id or case id. Cross-tenant access returns 404 so existence is not leaked. Idempotency keys and
  uniqueness constraints are per tenant.
- **Idempotency**: the `Idempotency-Key` header plus a SHA-256 hash of the normalised payload is stored with the case.
  Same key and hash replays the stored case; same key with a different hash is 409. The database is the arbiter:
  `unique(tenant_id, idempotency_key)` and `unique(tenant_id, investigation_id)`. Concurrent requests race on the
  insert, the loser catches the constraint violation, re-reads, and replays the winner's case. No application locks.
- **One case per investigation**: a second key for an already-cased investigation returns 409 `CASE_ALREADY_EXISTS`
  instead of creating a duplicate.
- **Provider downtime**: returns 200 with `PROVIDER_UNAVAILABLE` / `RETRY_LATER` and is not case-eligible. It is a
  distinct outcome from `NOT_FOUND` by construction (the provider signals it with an exception, not a status).
- **Token handling**: the payment token is returned in the response only for applied payments with a token, and is
  never persisted or logged. A reversed payment never returns a token even if the upstream still holds one.
- **Notification failure**: the case commits first, then notification is attempted outside the transaction. Failure is
  recorded as `notificationStatus=FAILED` and does not fail the request. Tradeoff: there is no automatic re-send job;
  a production version would add an outbox table and a retry worker.
- **Safe logging**: account numbers are masked, and tokens, notes, phone numbers and request bodies are never logged.
  Unexpected errors return a generic 500 body.
- **Investigations are persisted** as an audit trail and so a case can reference exactly what the agent saw.
- **Tests on H2 (PostgreSQL mode)** keep `mvn test` dependency-free. Tradeoff: Testcontainers would be closer to
  production for the concurrency test; the schema and unique constraints are identical either way.
- **Static bearer tokens** satisfy the brief. Real deployments would use JWTs or an identity provider.

## AI tool usage

I used Claude (Anthropic) to speed up scaffolding, boilerplate and test drafting. I reviewed the code and the design
decisions above, and can walk through any part of it.

## Not included

The optional Asterisk / AI voice bonus is not part of this submission. The server-configured tenant binding it
requires maps directly onto the existing token-to-tenant mechanism, so it can be added as a thin client of this API.
