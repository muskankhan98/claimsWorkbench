# ADR-003: Repairer messages are asynchronous via a transactional outbox

**Status:** accepted

## Context
The guiding questions ask what must be synchronous and what can be async. Partner systems are slower and less reliable than our DB.
An adjuster should never wait on, or lose a message to, a flaky partner.

## Decision
- **Synchronous:** everything that changes claim state (status, reserve, payment, notes) and *recording* a message.
- **Asynchronous:** *delivering* a message. `POST /messages` writes a `PENDING` row plus an audit event in one transaction and returns `202`.
  A scheduled dispatcher reads `PENDING` rows, calls the `RepairerGateway` outside any DB transaction, then records `SENT`, or
  increments `attempts` and ends in `FAILED` after N attempts. A failed message can be retried by the adjuster.
- The UI polls every 3 s only while something is `PENDING`.

## Alternatives considered
- **Call the partner inline:** simplest, but the request inherits partner latency/outages and can half-succeed.
- **Kafka/RabbitMQ:** the right answer at scale, overkill here. The outbox table is the same pattern with no new infrastructure.

## Consequences
At-least-once delivery: a crash between `send` and `markSent` re-sends. The partner API needs an idempotency key
(the message id) in a real integration. Single-instance poller only; multiple instances would need `FOR UPDATE SKIP LOCKED`.
