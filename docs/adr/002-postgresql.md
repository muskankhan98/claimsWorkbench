# ADR-002: PostgreSQL (Docker Compose), Flyway migrations

**Status:** accepted

## Context
Claims data is relational (claim, policy, claimant, adjuster, events) and money-bearing, so we want constraints, transactions and
exact decimals. Reviewers must still be able to run it locally.

## Decision
PostgreSQL 16 started by `docker compose up -d db`. Schema owned by Flyway (`V1__init_schema.sql`), Hibernate set to `validate`.
Money is `NUMERIC(14,2)` / `BigDecimal`. DB-level `CHECK` constraints back up service rules (`paid <= reserve`, non-negative).
Migrations use portable SQL so the integration tests run the same migrations on H2 in PostgreSQL mode (no Docker needed for `mvn test`).

## Alternatives considered
- **H2 for everything:** zero setup, but hides PostgreSQL behaviour and is a weak production story.
- **Document store:** claims have strong relational integrity and aggregate queries (exposure), so no.

## Consequences
Reviewers need Docker to run the app (not to run tests). H2-vs-PostgreSQL differences are a known risk; Testcontainers would
close it and is on the next-steps list.
