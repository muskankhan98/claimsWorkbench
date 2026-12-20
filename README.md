# ProtectYou Claims Workbench

A fullstack workbench for claims adjusters: see your caseload and what is overdue, open a claim, move it through its
lifecycle, manage reserve and payments (and so liability exposure), attach documents and message partner repairers.

- **Backend:** Java 21, Spring Boot 3.3, Spring Data JPA, Flyway, PostgreSQL
- **Frontend:** React 18, TypeScript, Vite, TanStack Query
- **Docs:** `docs/adr/` (decisions), `AI_JOURNAL.md` (AI working log), Swagger UI at `/swagger-ui.html` when running

## Run locally

Prerequisites: JDK 21, Maven 3.9+, Node 20+, Docker (for PostgreSQL).

```bash
# 1. database
docker compose up -d db

# 2. backend (http://localhost:8080) - Flyway creates the schema, demo data (48 claims, 6 markets) is seeded on first start
cd backend
mvn spring-boot:run

# 3. frontend (http://localhost:5173)
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 and pick an adjuster in the top-right ("Working as"). Each adjuster has their own caseload.

Tests:

```bash
cd backend  && mvn test        # unit + integration (H2 in PostgreSQL mode, no Docker needed)
cd frontend && npm test        # vitest
```

Configuration lives in `backend/src/main/resources/application.yml` (DB URL via `DB_URL`, `DB_USER`, `DB_PASSWORD`;
SLA days; the simulated repairer failure rate, set `claims.simulated-failure-rate: 0` to turn off the flaky partner).

## What the adjuster can do

| Need | Where |
|---|---|
| "What should I work on?" | Caseload: oldest-first by default, **overdue** (past SLA) rows highlighted, tiles for overdue / awaiting info / new, status chips, search, sort, paging |
| "What are we exposed to?" | Exposure panel (reserve, paid, outstanding by market and currency) and per-claim financials |
| Progress a claim | Status buttons show **only the legal next states**; denying or requesting info requires a reason |
| Manage money | Set reserve (checked against policy limit and amount paid), record payments (checked against outstanding) |
| Evidence and comms | Documents tab (upload/download), Messages tab (partner repairers, async delivery with retry), Timeline (full audit trail and notes) |

## Design in brief

**Entities:** `Claim` (aggregate root, lifecycle + money + version), `Policy`, `Claimant`, `Adjuster`, `ClaimEvent` (append-only audit),
`ClaimDocument`, `RepairerMessage` (doubles as outbox), `Repairer`.

**Lifecycle:** `NEW -> UNDER_REVIEW <-> INFO_REQUESTED`, `UNDER_REVIEW -> APPROVED -> SETTLED -> CLOSED`, `DENIED` from review states (reopenable).
The transition table lives in one place (`ClaimStatus`) and the API returns `allowedTransitions` so the UI never hard-codes rules.

**API contract** (JSON, RFC 7807 errors with a stable `code`; full schema in Swagger UI):

| | |
|---|---|
| `GET /api/claims?adjusterId&status&type&q&overdue&sortBy&dir&page&size` | caseload list (paged, filtered; sort keys are whitelisted) |
| `GET /api/claims/{id}` | detail, including `version` and `allowedTransitions` |
| `POST /api/claims/{id}/transitions` | `{target, note, expectedVersion}` |
| `PUT /api/claims/{id}/reserve`, `POST /api/claims/{id}/payments` | financial changes (`expectedVersion` required) |
| `POST/GET /api/claims/{id}/notes`, `GET .../events` | audit trail |
| `POST/GET /api/claims/{id}/documents`, `GET /api/documents/{id}/content` | multipart upload, download |
| `POST/GET /api/claims/{id}/messages` (202), `POST /api/messages/{id}/retry` | async partner messaging |
| `GET /api/caseload/summary`, `GET /api/exposure` | tiles and exposure panel |

The contract is **defined by the backend** (`web/Dtos.java`, exposed as OpenAPI); the frontend's `types.ts` mirrors it. In a
multi-team setting I would generate the TypeScript client from the OpenAPI spec so drift becomes a build error.

### Key decisions (see `docs/adr/`)

1. Modular monolith, not microservices; ports isolate what leaves the process (001)
2. PostgreSQL + Flyway; DB constraints back up service rules (002)
3. Sync for state changes, **async outbox** for partner delivery; 202 + polling (003)
4. **Optimistic concurrency** via `expectedVersion`: 409 on stale writes, never last-write-wins (004)
5. Store file then commit metadata, compensate on failure (005)
6. React + TanStack Query for server state, freshness via refetch and polling (006)
7. Exposure = reserve - paid, **never summed across currencies** (007)

### Handling failure

- **Partial writes:** each command is one DB transaction (state, audit event); document upload is compensated; messages are persisted before delivery.
- **Stale data:** version check (409) plus background refetch; UI shows "Load latest".
- **Slow or down partner:** never on the request path; retries then `FAILED` with manual retry.
- **Backend unreachable / slow:** typed `ApiError` with a network code; the UI keeps last known data and shows a banner. Query retries skip 4xx.
- **Validation:** Bean Validation to 400 with a per-field map; business rules to 422 with readable text.

## Known gaps and what I would do next

Roughly in priority order:

1. **AuthN/Z.** The "Working as" picker is a stand-in. Need SSO, per-market data access, and approval authority limits on reserve/payment.
2. **Verify on real PostgreSQL in CI** (Testcontainers) instead of H2 PostgreSQL mode; add a concurrency test that fires two simultaneous transitions.
3. **Idempotency keys** on payments and messages (double-click or retry could double-pay today; the version check narrows but does not eliminate it).
4. **Document hardening:** content sniffing and AV scan, object storage, signed download URLs, cleanup job for orphaned files.
5. **Exposure depth:** FX conversion for group totals, recoveries/subrogation, trend over time, alerting when reserve nears coverage limit. Reserve history is only in the audit log.
6. **Frontend:** filters in the URL, optimistic updates on status change, accessibility pass, component and Playwright e2e tests, generated API client.
7. **Operability:** structured logging with correlation ids, metrics on dispatcher lag and failure rate, `SKIP LOCKED` for multi-instance dispatch.
8. **Layering:** `service` currently imports the `web.Dtos` records. I would move the DTOs to an `api` package or map in the controller.

## Verification status

See the "Verification" section of `AI_JOURNAL.md`: the code was written in a sandbox without package-registry access, so first
`mvn test` / `npm test` on your machine is the first real compile and run.
