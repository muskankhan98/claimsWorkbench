# ADR-006: React + TypeScript + Vite, TanStack Query for server state

**Status:** accepted

## Context
Adjusters work in dense, list-and-detail screens, with data that other people change. Most "state" in this app is
server state (claims, events, exposure), not client state.

## Decision
- **React + TypeScript + Vite:** fast to build, strong typing against the API contract (`types.ts` mirrors `Dtos.java`), widest hiring/panel familiarity.
- **TanStack Query** for all server state: cache + background refetch (freshness), `keepPreviousData` (no flicker while paging/filtering),
  per-query loading/error states, mutations with targeted invalidation, and conditional polling (messages).
- Local component state for forms, and filters live in the page. No Redux: it would duplicate the cache.
- Vite dev proxy (`/api` -> :8080) keeps it same-origin in dev; CORS is also configured server-side.

## Alternatives considered
- **Angular:** heavier, batteries-included; fine for a large team, more ceremony for this scope.
- **Server-rendered (Thymeleaf/HTMX):** simplest for CRUD, but rich filtering, tabs, polling and optimistic UX are more natural in a SPA.
- **Redux Toolkit / RTK Query:** viable, but more boilerplate for the same caching semantics.

## Consequences
Filters are not yet in the URL, so a filtered list cannot be shared or restored on reload (next-steps item).
