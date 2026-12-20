# AI Working Journal

> Format: what I asked, what the AI produced, **what I accepted / changed / rejected and why**.
> Sections marked **[YOU]** are for you to complete honestly after you have reviewed the code; the panel
> evaluates *your* direction and judgement, so do not leave them as the AI wrote them.

## Tooling

- Claude (Sonnet 5.5) in the Claude app with a Linux sandbox, used for design, scaffolding, code, tests and docs.
- Sandbox had **no access to Maven Central / npm**, so nothing was compiled or executed (see Verification).

## Timeline

### 1. Reading the brief and choosing direction
**Prompt:** "read this doc, ask any question you have." (take-home brief attached)
**AI output:** Summarised the brief and asked four decisions: frontend, database, architecture shape, and working mode.
**My decisions:** React + TypeScript + Vite; PostgreSQL via Docker Compose; modular monolith; "AI builds it all, I review".
**[YOU]** Why did you choose these? What alternatives did you weigh (Angular? H2 for easy reviewing? two services?)
and what would have changed your mind?

### 2. Domain and data model
**AI output:** Entities (claim, claimant, policy, adjuster, event, document, repairer message), a status state machine, and
exposure as `reserve - paid` grouped by currency.
**Things the AI did that I want to be able to defend:** the transition table in one enum; audit events as append-only;
DB `CHECK` constraints mirroring service rules; never summing across currencies.
**[YOU]** What did you change? Examples worth considering: authority limits, a separate `Payment`/`Reserve` ledger table instead of two
columns plus audit events, deductible handling, claim-to-policy coverage checks.

### 3. Backend build
**AI output:** Spring Boot service, Flyway migration, JPA entities, services, controllers, RFC 7807 error handling, outbox dispatcher, seed data, tests.

**Mistakes the AI made and caught on its own review pass (before any human review):**
1. `DocumentService.persist` was annotated `@Transactional` but called via `this` (self-invocation), so Spring's proxy would skip the
   transaction. Fixed with `TransactionTemplate`.
2. JPQL `(:adjusterId is null or ...)` is a known failure mode on PostgreSQL (untyped null parameter).
   Replaced with explicit query variants.
3. The exception handler extended `ResponseEntityExceptionHandler` *and* declared its own handlers, which risks an
   ambiguous-mapping startup failure. Rewrote it as a plain `@RestControllerAdvice` that passes Spring's own `ErrorResponse` exceptions through.
4. `count` used as a JPQL alias (a keyword); renamed to `cnt`.
5. Priority sorting would have sorted an enum column alphabetically (`HIGH < LOW < MEDIUM`), so priority was dropped from sortable fields instead of shipping a wrong sort.

**[YOU]** Add the places *you* found the AI was wrong or over-engineered when you read the code, and anything you overrode.
Candidates to examine critically: is the outbox too much for this scope? Is `expectedVersion` in the body better than `If-Match`?
Is `service` importing `web.Dtos` acceptable? Is H2-in-PostgreSQL-mode a good enough test substitute?

### 4. Frontend build
**AI output:** Caseload page (tiles, filters, sortable/paged table with SLA highlighting), claim page (facts, policy, financials, actions, tabs),
TanStack Query for server state, 409 "Load latest" handling, polling only while messages are pending.
**[YOU]** What did you reject or change in the UX? Does it match how an adjuster actually works (queue triage first)?

### 5. Docs
**AI output:** 7 short ADRs, this README (including honest gaps list), this journal.
**[YOU]** Edit the ADRs so they are in your voice and reflect trade-offs you can argue in the "why not X?" session.

## Verification

| Check | Status |
|---|---|
| Frontend TypeScript **syntax** parse (local `tsc`) | passed, 0 syntax errors |
| Frontend type-check, `vitest`, `vite build` | **not run**: no npm registry access in the sandbox |
| Backend compile, `mvn test` | **not run**: no Maven Central access in the sandbox |
| Running app against PostgreSQL | **not run** |

**[YOU]** Run all of these first and record the result here, including anything that failed and how you fixed it. Compile-level
errors in the AI's first pass are plausible and are exactly the evidence of critical engagement this section should show.

## Reflection  **[YOU]**

- Where did AI speed you up most, and where did it slow you down or send you the wrong way?
- What would you not trust it with again?
- Roughly how much time did you spend (hard cap 5 h)?
