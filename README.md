# Procurement Workflow API

[![CI](https://github.com/veekays843/procurement-workflow/actions/workflows/ci.yml/badge.svg)](https://github.com/veekays843/procurement-workflow/actions/workflows/ci.yml)

A multi-tenant REST API for **purchase requisitions, multi-level approvals and purchase orders**, built with Java 21, Spring Boot 3 and PostgreSQL.

It is a focused, self-contained slice of [Procurement OS](https://github.com/veekays843/engineering-case-studies/blob/main/procurement-os.md), a larger procurement platform I built. The full product is private; this repository shows the core workflow and the engineering approach in code you can read and run.

## The problem

In many organisations a purchase starts as a paper form that is walked between offices for signatures. Nobody can see where a request is stuck, approvals happen in chat without a record, and the same request can be ordered twice. This API models the process with explicit rules: who must approve, in which order, at which amount, and what happens next.

## Features

- **Requisitions** with line items; money held as integer cents.
- **Approval chains configured per organisation** by amount: for example, a manager approves everything, finance joins from USD 1,000, a director from USD 10,000.
- **Strict approval rules**: levels in order, the right role for each level, nobody approves their own request, comments required to return or reject.
- **Return for changes and resubmit**, which rebuilds the chain from the new total.
- **Purchase orders** raised only from fully approved requisitions, by procurement officers, and only once.
- **Per-organisation document numbers** (PR-000001, PO-000001), allocated atomically.
- **Append-only audit trail** of every state change, written in the same transaction.
- **Multi-tenancy enforced by PostgreSQL row-level security**: one organisation can never read or write another's data, even through unfiltered SQL.
- **JWT authentication** with role-based authorisation, **RFC 9457 problem details** for errors, and **OpenAPI** documentation.

## Tech stack

Java 21 · Spring Boot 3.4 · Spring Security (OAuth2 resource server, JWT) · Spring Data JPA / Hibernate · PostgreSQL 16 · Flyway · springdoc-openapi · JUnit 5 · AssertJ · Testcontainers · Gradle · GitHub Actions

## Architecture

```mermaid
flowchart LR
    C[Client] -->|HTTPS + Bearer token| W
    subgraph App[Spring Boot application]
        W[web<br/>controllers · validation · problem details]
        A[application<br/>use-case services · one transaction each]
        D[domain<br/>Requisition · PurchaseOrder · ApprovalRule<br/>business rules, repository interfaces]
        I[infrastructure<br/>security · tenancy · JPA and JDBC adapters]
        W --> A --> D
        I --> D
    end
    I -->|connection tagged with organisation| DB[(PostgreSQL<br/>row-level security)]
```

Dependencies point inwards. Business rules live in the domain classes and are unit-tested without Spring. See the [decision records](docs/adr) for why.

### Requisition lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> SUBMITTED: submit (chain snapshotted)
    SUBMITTED --> SUBMITTED: approve (more levels pending)
    SUBMITTED --> APPROVED: approve (last level)
    SUBMITTED --> RETURNED: return for changes
    RETURNED --> SUBMITTED: edit and resubmit
    SUBMITTED --> REJECTED: reject
    APPROVED --> ORDERED: issue purchase order
    REJECTED --> [*]
    ORDERED --> [*]
```

### How tenant isolation works

1. The access token carries the user's organisation (`org` claim).
2. `TenantFilter` puts that organisation in a request-scoped holder.
3. `TenantAwareDataSource` writes it into a PostgreSQL session setting every time a connection leaves the pool.
4. Each table's row-level security policy only returns and accepts rows for that organisation. The application's database role does not own the tables, so it cannot bypass the policies.

## Project structure

```
src/main/java/io/github/veekays843/procurement
├── domain/            Requisition, PurchaseOrder, ApprovalRule, ApprovalStep, LineItem, Repositories
├── application/       RequisitionService, PurchaseOrderService, read models
├── web/               REST controllers, request validation, error mapping
└── infrastructure/
    ├── security/      token endpoint, JWT configuration, user lookup
    ├── tenancy/       tenant scope, tenant-aware DataSource, request filter
    └── persistence/   Spring Data repositories, document numbering, audit log
src/main/resources/db
├── migration/         schema, row-level security policies, privileges
└── demo/              two demo organisations and their users
docs/adr/              architecture decision records
```

## Running locally

Requires Java 21 and Docker (for PostgreSQL).

```bash
cp .env.example .env          # then replace the values
docker compose up -d          # PostgreSQL 16 on localhost:5432
set -a && . ./.env && set +a  # load the variables into your shell
./gradlew bootRun
```

On Windows PowerShell, set the variables from `.env` with `$env:NAME = "value"` before `.\gradlew.bat bootRun`.

The API starts on `http://localhost:8080`. Interactive documentation: `http://localhost:8080/swagger-ui.html`.

### Demo users

Two organisations are seeded. Every password is `password`.

| User | Organisation | Roles |
|---|---|---|
| `nw.requester` | Northwind Trading | REQUESTER |
| `nw.manager` | Northwind Trading | REQUESTER, MANAGER |
| `nw.finance` | Northwind Trading | REQUESTER, FINANCE |
| `nw.director` | Northwind Trading | REQUESTER, DIRECTOR |
| `nw.buyer` | Northwind Trading | REQUESTER, PROCUREMENT_OFFICER |
| `cs.requester` | Contoso Schools | REQUESTER |
| `cs.manager` | Contoso Schools | REQUESTER, MANAGER |

Northwind's chain: manager for any amount, finance from USD 1,000, director from USD 10,000. Contoso's chain: manager only.

## API

| Method | Path | Who | What |
|---|---|---|---|
| POST | `/api/auth/token` | any user (HTTP Basic) | Get an access token |
| GET | `/api/requisitions` | signed in | List your organisation's requisitions |
| GET | `/api/requisitions/{id}` | signed in | One requisition with lines and approvals |
| POST | `/api/requisitions` | signed in | Create a draft |
| PUT | `/api/requisitions/{id}` | requester | Edit a draft or returned requisition |
| POST | `/api/requisitions/{id}/submit` | requester | Submit for approval |
| POST | `/api/requisitions/{id}/approve` | role of the current level | Approve the current level |
| POST | `/api/requisitions/{id}/return` | role of the current level | Return for changes (comment required) |
| POST | `/api/requisitions/{id}/reject` | role of the current level | Reject (comment required) |
| POST | `/api/requisitions/{id}/purchase-order` | procurement officer | Issue a purchase order |
| GET | `/api/purchase-orders` | signed in | List purchase orders |
| GET | `/api/purchase-orders/{id}` | signed in | One purchase order |

### Example: from request to purchase order

```bash
API=http://localhost:8080
token() { curl -s -u "$1:password" -X POST $API/api/auth/token | jq -r .accessToken; }

# 2 laptops at USD 850.00 = USD 1,700.00, so a manager and finance must approve
ID=$(curl -s -X POST $API/api/requisitions \
  -H "Authorization: Bearer $(token nw.requester)" -H 'Content-Type: application/json' \
  -d '{"title":"Laptops for finance team","lines":[{"description":"Laptop","quantity":2,"unitPriceCents":85000}]}' | jq -r .id)

curl -s -X POST $API/api/requisitions/$ID/submit  -H "Authorization: Bearer $(token nw.requester)" | jq '.status, [.approvals[].requiredRole]'
curl -s -X POST $API/api/requisitions/$ID/approve -H "Authorization: Bearer $(token nw.manager)"   | jq .status
curl -s -X POST $API/api/requisitions/$ID/approve -H "Authorization: Bearer $(token nw.finance)"   | jq .status

curl -s -X POST $API/api/requisitions/$ID/purchase-order \
  -H "Authorization: Bearer $(token nw.buyer)" -H 'Content-Type: application/json' \
  -d '{"supplierName":"Harare Office Supplies"}' | jq '.number, .status'
```

Errors come back as problem details:

```json
{ "type": "about:blank", "title": "Forbidden", "status": 403,
  "detail": "You cannot approve your own requisition", "instance": "/api/requisitions/…/approve" }
```

## Tests

```bash
./gradlew test
```

- **Unit tests** (`RequisitionTest`) cover the business rules without Spring or a database: chain selection by amount, level order, separation of duties, return and resubmit, rejection, ordering once.
- **Integration tests** boot the whole application against a real PostgreSQL started by Testcontainers (Docker required):
  - `RequisitionWorkflowIT` drives the full flow through the HTTP API, including authorisation failures and validation errors.
  - `TenantIsolationIT` proves isolation at the database level: unfiltered SQL sees only the current organisation, cross-organisation writes are refused, and the audit trail cannot be updated or deleted by the application's role.

To run the integration tests against an existing PostgreSQL server instead of Docker, set `TEST_DB_ADMIN_URL` (for example `jdbc:postgresql://localhost:5432/postgres`) and, if needed, `TEST_DB_USER` and `TEST_DB_PASSWORD`. A fresh database is created for each run.

## Scope

Deliberately left out to keep the slice small: RFQs and vendor bidding, goods receipts, invoices and three-way matching, budgets, notifications, and a user interface. These exist in the full product and are described in the [case study](https://github.com/veekays843/engineering-case-studies/blob/main/procurement-os.md). In production, Procurement OS uses an OpenID Connect provider (Keycloak) instead of the built-in token endpoint here.

## Licence

MIT
