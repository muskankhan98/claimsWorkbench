# ADR-007: Liability exposure = outstanding reserve, grouped by currency

**Status:** accepted

## Context
"What does the system need to know about outstanding liability exposure?" Six markets means several currencies.

## Decision
- Each claim has a **reserve** (what we expect to pay) and **paid**. **Outstanding exposure = reserve - paid.**
- Claims in `NEW .. SETTLED` carry exposure; `DENIED` and `CLOSED` do not.
- Exposure is aggregated **per market and currency in SQL** and never summed across currencies (no FX in scope).
- Guard rails: reserve >= paid, reserve <= policy coverage limit, payment <= outstanding, a claim cannot close with outstanding reserve,
  payments only when `APPROVED`/`SETTLED`. The DB also enforces `paid <= reserve`.

## Consequences
No incurred-but-not-reported, subrogation/recovery, reinsurance, or authority limits yet. There is also no FX conversion
for a group-level total. These are listed as next steps.
