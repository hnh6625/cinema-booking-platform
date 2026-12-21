# ADR-0002: Concurrency strategy for seat holds and booking state changes

- **Status:** Accepted
- **Date:** 2026-12-21

## Context

Two races must be resolved by the application and the database together:

1. **Seat claim.** Many requests may try to hold the same seat at the same moment.
2. **Booking state change.** A `PENDING` booking can be changed by several actors at almost the same instant: a payment, the expiry job, and the User releasing the hold.

PostgreSQL's default isolation level is `READ COMMITTED`, so code that reads a seat and then writes it can lose an update: two requests both read `AVAILABLE`, both write `HELD`, and nobody gets an error. An experiment confirmed this; the later write silently overwrote the earlier one.

The schema already prevents some invalid states: one `PENDING` booking per User (BR-17), a `HELD` or `SOLD` seat must reference a booking while an `AVAILABLE` seat must not (`CHECK`), and `booking_id` must reference an existing booking (foreign key). It cannot prevent two different Users from both claiming the same seat, because both resulting rows satisfy every constraint. That gap is what this decision closes.

## Decision drivers

1. **Correctness.** With 200 concurrent requests for one seat exactly one succeeds (NFR-02), and a hold is all-or-nothing (BR-19).
2. **Little wasted work on hot seats.** Losers should fail early.
3. **Short lock windows and few held connections.** The connection pool is small (10 by default).
4. **Simplicity and testability.** The outcome should be one value that is easy to check and test.

## Options considered

| Aspect | Optimistic (`@Version`) | Pessimistic (`SELECT ... FOR UPDATE`) | Conditional `UPDATE` |
|---|---|---|---|
| Winner | First to write successfully | First to acquire the lock | First to acquire the row lock during the update |
| Loser | Does all earlier work, then gets an exception at write time | Waits in line, then sees `HELD` and must reject itself | Waits for the winner, then gets `0` rows updated |
| Holds a connection while waiting | No | Yes, from the read until commit | Yes, but only from the update until commit |
| Deadlock risk | Very low | High if locks are taken in the wrong order | Low, but lock order inside one statement is not guaranteed |
| All-or-nothing | Exception, then rollback | Check each seat, then rollback | Compare rows updated with seats requested, then rollback |
| New column needed | Yes (`version` on `showtime_seats`) | No | No |
| Code complexity | Load entities, map exceptions, retry logic | Ordered locking query plus a check after locking | One statement and one number to compare |

## Decision

**Seat claim.** Use a single conditional `UPDATE` inside the hold transaction. It changes the requested seats to `HELD` for the new booking only where they are claimable, and returns the number of rows changed. If that number differs from the number of seats requested, the service throws, the whole transaction rolls back (including the booking row and any seat already changed), and the response is `409`. Claimable includes seats whose hold has expired (BR-20); the exact statement is designed in US-15.

**Booking state changes.** Every transition of a `PENDING` booking (payment success, expiry, release) is a conditional `UPDATE` of the form "set the new state where the booking is still `PENDING`" (plus `expires_at > :now` for payment, `expires_at <= :now` for expiry). Exactly one actor changes one row; the others change none and do nothing further.

**Rules.**
- The time in these conditions is the instant read from the injected `Clock`, passed as a parameter, not the database `now()`. `expires_at` is computed from the same clock, and tests can control it.
- The expiry and release conditions live in the SQL statement, not in Java. Reading in Java and writing afterwards would leave a window in which the data changes (check then act).
- A payment that loses to expiry is recorded as `FAILED` (`HOLD_EXPIRED`) and its charge is voided. The charge happened outside the database transaction, so a rollback cannot undo it; a compensating `void` is required.
- A seat that is already held is a business answer: `409`, no retry. A deadlock (SQLSTATE `40P01`) is a transient failure: the hold is retried once in a new transaction, and the event is logged as a warning. If it fails again, the response is `409`.
- The seat ids are sorted before use as good practice. A single `UPDATE ... IN (...)` does not guarantee lock order, so deadlocks remain possible and are handled as above.

## Rationale

1. **Fewest wasted steps on hot seats.** With 200 requests on one seat, optimistic locking lets all of them do their work and fail at the end; the conditional update fails the losers at the claim itself.
2. **All-or-nothing with one comparison.** The row count tells whether every seat was claimed, and the transaction rollback removes any partial result (BR-19).
3. **Short lock window and no schema change.** The lock exists only from the update until commit, and no `version` column is needed. This fits the small connection pool.
4. **One mechanism for both races.** The same "change it only if it is still in the expected state" statement resolves seat claims and booking transitions, so the system has one concurrency idea to explain and test.

## Alternatives rejected

- **Optimistic locking:** rejected because on a hot seat every loser repeats the whole flow before failing, a version conflict does not say whether the seat was taken or something harmless changed, and it needs a new column. It would fit if conflicts were rare.
- **Pessimistic locking:** rejected because it holds the lock and a connection from the first read, which is the longest window of the three, and it needs ordered locking to avoid deadlocks. It would fit if the work done under the lock were long and had to be exclusive.

## Consequences

**Positive**
- A single statement and a single number decide the outcome, and it is easy to test.
- No migration is needed for concurrency.

**Trade-offs and costs**
- Native SQL bypasses the JPA persistence context. The hold flow must not load seat entities in the same transaction, or it must clear the context after the update.
- The statement reports how many seats were claimed, not which ones failed.
- Lock order inside one statement is not guaranteed, so deadlocks are possible and must be handled as transient errors.

**Follow-ups**
- US-15 designs the claim condition so that seats with an expired hold are claimable (BR-20) and decides the retry policy for deadlocks.
- Tests that prove this decision: 200 concurrent requests for one seat (exactly one succeeds, the rest get `409`); a request for three seats when one is already held (`409`, and all three seats unchanged); a payment racing the expiry job (exactly one wins, and the loser changes nothing).

## When to revisit

Also it if `40P01` appears in the logs during the Sprint 6 load test. The planned fix is to lock the requested seats first with `SELECT ... ORDER BY seat_id FOR UPDATE`, which gives every request the same lock order.