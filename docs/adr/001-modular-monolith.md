# ADR-001: Modular monolith, not microservices

**Status:** accepted

## Context
The brief asks whether the backend is one service or several. Scope is a 2-5 hour build with one team and one deployable.
The domains (claims, documents, partner messaging, exposure reporting) share one transactional boundary: a status change,
its audit event and the financial update must commit together.

## Decision
One Spring Boot service with clear internal seams: `domain`, `repository`, `service`, `web`, plus ports with adapters
for the two things that leave the process (`RepairerGateway`, `DocumentStorage`).

## Alternatives considered
- **Separate messaging service.** Gives independent scaling and failure isolation for partner comms, but needs a broker, a
  distributed-consistency story and two deployables. The outbox table (ADR-003) gives most of the isolation benefit now.
- **Backend-for-frontend plus core service.** Premature: there is one client.

## Consequences
Simple local run, real ACID transactions. The ports mean messaging could be extracted later by swapping the dispatcher for a
broker consumer without touching claim logic. Cost: one failure domain, one scaling unit.
