# ADR-004: Optimistic concurrency with version in the API contract

**Status:** accepted

## Context
Adjusters keep claims open for a long time while others (and systems) change them. A last-write-wins update could silently
overwrite a reserve change or status move: a financial-control problem, not just a UX one.

## Decision
- `Claim` carries a JPA `@Version`, exposed as `version` on every claim response.
- Every state-changing request (`transitions`, `reserve`, `payments`) must send `expectedVersion`.
  Mismatch returns **409 `STALE_VERSION`**. The JPA version is a second line of defence against true races
  (`OptimisticLockingFailureException` is mapped to the same 409).
- The UI shows "Out of date / Load latest" rather than retrying silently. Open pages refetch on a timer and on window focus
  (list 30 s, claim 20 s) so most staleness is seen before the user acts.
- Notes and messages are append-only and do not need the version.

## Alternatives considered
- **ETag / If-Match header:** more RESTful, but a body field is easier to evidence in tests and in the UI types.
- **Pessimistic locking:** blocks other adjusters and leaves locks behind if a browser tab is abandoned.
- **WebSocket/SSE push:** better freshness, more moving parts. Polling is enough for this workflow.

## Consequences
Clients must carry the version. An adjuster can lose a form's input to a conflict; mitigated by keeping the form state and
showing the fresh data beside it.
