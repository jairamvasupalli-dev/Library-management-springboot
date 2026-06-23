# Library Kata — Architecture, Design & Interview Guide

This document accompanies the code. It explains *why* the project looks the way
it does, the trade-offs taken, where it would go next at scale, and a set of
talking points to walk an interviewer through confidently.

---

## 1. Architecture explanation

### Layered architecture with a one-way dependency rule

```
        ┌─────────────────────────────────────────────┐
HTTP →  │ controller   (BookController, UserController) │  thin, no logic
        └───────────────┬─────────────────────────────┘
                        │ depends on ↓ (interface)
        ┌───────────────▼─────────────────────────────┐
        │ service      (LibraryService / …Impl)         │  business rules + tx
        └───────────────┬─────────────────────────────┘
                        │ depends on ↓
        ┌───────────────▼─────────────────────────────┐
        │ repository   (Spring Data JPA interfaces)     │  persistence
        └───────────────┬─────────────────────────────┘
                        │ operates on ↓
        ┌───────────────▼─────────────────────────────┐
        │ entity       (Book, User, BorrowTransaction)  │  JPA domain model
        └───────────────────────────────────────────────┘

  cross-cutting:  dto (API contract) · mapper (entity↔dto) ·
                  exception (domain errors + @RestControllerAdvice) ·
                  config (Clock, OpenAPI)
```

Each layer depends only on the layer beneath it, and the controller depends on
the **`LibraryService` interface**, not the implementation. Dependencies point
inward toward the domain; the web and persistence concerns sit at the edges.

### Request lifecycle (borrow a book)

1. `BookController.borrowBook` receives `POST /api/v1/books/{id}/borrow`, Bean
   Validation checks the body (`@Valid BorrowRequest`).
2. `LibraryServiceImpl.borrowBook` opens a transaction, loads the user and book,
   enforces the invariants, flips `available`, and persists a
   `BorrowTransaction`.
3. `BookMapper` converts the entity to a `BookResponse` DTO.
4. Any thrown domain exception is caught by `GlobalExceptionHandler` and
   rendered as a consistent `ApiError`.

---

## 2. Design decisions

| Decision | Rationale |
|---|---|
| **`BorrowTransaction` ledger** instead of a simple `borrowedBy` column on `Book` | Borrow/return is an event with a history. A ledger row per cycle gives an audit trail, supports "what did this user borrow" and future reporting, and keeps the door open for due dates/fines without schema churn. |
| **`service` is an interface + impl** | Lets the controller and tests depend on an abstraction (DIP). Swappable implementation, mockable boundary. |
| **DTOs as Java `record`s; entities never leave the service** | Immutable, concise API contract. Prevents lazy-loading-in-the-view bugs and accidental exposure of JPA internals (`@Version`, relationships). |
| **MapStruct for mapping** | Compile-time generated, zero-reflection mappers. No hand-written boilerplate to drift out of sync, and nothing to unit-test in the mapping itself. |
| **Injected `Clock` bean** | Time becomes a dependency, so `borrowDate`/`returnDate` are asserted against a fixed instant. No `Instant.now()` scattered through logic. |
| **Optimistic locking (`@Version`) on `Book`** | The `available` flag is the contended resource. `@Version` turns a lost-update race into a 409 instead of a double-lend. |
| **`open-in-view: false`** | Forces all lazy access inside the transactional service boundary, surfacing N+1 and `LazyInitializationException` issues at dev time rather than masking them. |
| **Constructor injection everywhere (`@RequiredArgsConstructor`)** | Immutable, final dependencies; trivially testable without a Spring context; no field injection. |
| **`@RestControllerAdvice` for one error shape** | Every failure returns the same `ApiError` envelope and the correct status — controllers stay free of try/catch. |
| **`defer-datasource-initialization: true`** | `data.sql` seeds members *after* Hibernate creates the schema, avoiding the "table not found" ordering trap. |

---

## 3. Trade-offs made

- **Single physical copy per book.** `available` is a boolean, not a stock
  count. Simpler invariant and lock target; the cost is that multi-copy holdings
  would need an inventory/copy entity. Chosen deliberately for the kata scope.
- **H2 in-memory + `ddl-auto: update`.** Zero-setup and great for a demo, but
  not how you run production. The real answer is Flyway/Liquibase migrations
  against Postgres (see §4).
- **No authentication.** The borrowing user is supplied in the request body.
  Production would derive identity from the security context, not the payload.
- **Members are seeded, not managed.** The kata defines no user-management
  endpoints, so two members are seeded via `data.sql`. Kept honest rather than
  inventing scope.
- **`@Transactional` rollback in the integration test.** Keeps tests isolated on
  a shared in-memory DB. The trade-off is it doesn't exercise real commit
  boundaries; acceptable for this layer of testing.
- **MapStruct impls excluded from coverage.** They're generated; testing them
  tests the framework. Business code is held to 100%.

---

## 4. Future scalability improvements

1. **Database & migrations.** Move to PostgreSQL with Flyway; remove
   `ddl-auto`. Versioned, reviewable schema changes.
2. **Multi-copy inventory.** Introduce `BookCopy` (or a `totalCopies` /
   `availableCopies` pair) so a title can have many lendable copies; borrow
   decrements availability atomically.
3. **Concurrency at scale.** For high contention, complement optimistic locking
   with a short pessimistic lock (`SELECT … FOR UPDATE`) on the specific copy,
   or move the availability decrement into a single conditional `UPDATE`.
4. **Pagination.** `GET /users/{id}/borrowed-books` should return a `Page`
   (`Pageable`) once a member can have a long history.
5. **Domain events.** Publish `BookBorrowed` / `BookReturned` events
   (Spring `ApplicationEventPublisher` → outbox → Kafka) for notifications,
   fines, and read-model projections without coupling.
6. **Caching.** Cache hot catalog reads (Caffeine/Redis) with eviction on
   borrow/return.
7. **Observability.** Add Actuator, Micrometer metrics, and a `correlationId`
   (MDC) propagated into the structured logs.
8. **API versioning & contract tests.** The `/api/v1` prefix is already in
   place; add consumer-driven contract tests (Spring Cloud Contract).
9. **Resilience.** Rate limiting and a retry/circuit-breaker (Resilience4j) on
   the borrow endpoint to absorb the optimistic-lock retry loop gracefully.

---

## 5. Interview talking points

Use these as a script — each is a sentence you can expand on.

- **"It's not CRUD — it's a domain with invariants."** Borrowing isn't a column
  write; it's a guarded state transition recorded as a transaction. I enforce
  ISBN uniqueness, single-copy availability, and return-by-borrower in one place.
- **"I made time a dependency."** Injecting `Clock` is the reason every
  timestamp assertion is deterministic and the suite has no flaky `now()` checks.
- **"The race condition has a real answer."** `@Version` on `Book` means two
  concurrent borrows can't both win — the loser gets a 409, mapped centrally.
  I can talk about escalating to pessimistic locking under contention.
- **"Errors have one shape."** A single `@RestControllerAdvice` produces the
  `ApiError` envelope for 400/404/409/500, so clients get predictable responses
  and controllers carry no error handling.
- **"DTOs are the contract; entities never leak."** Records in, records out,
  MapStruct in between — `open-in-view: false` keeps lazy loading honest.
- **"Coverage is enforced, not aspirational."** The JaCoCo gate fails the build
  below 100% line/branch on business code; generated and config code is excluded
  with intent, not to game the number.
- **"SOLID in the small."** SRP (thin controllers, mappers, focused exception
  handlers), DIP (controller → service interface, injected `Clock`), OCP (new
  error types just add a handler method).
- **"I know what I cut and why."** Single-copy model, seeded users, H2 — each is
  a conscious scope decision with a clear production upgrade path.

---

## 6. SOLID & clean-code checklist (where to point in the code)

| Principle | Evidence |
|---|---|
| **S**RP | `BookMapper`/`BorrowTransactionMapper` only map; controllers only adapt HTTP; each handler method maps one failure class. |
| **O**CP | Adding an error type = add an `@ExceptionHandler` method; no existing code changes. |
| **L**SP | `LibraryServiceImpl` is fully substitutable for `LibraryService`; tests use the abstraction. |
| **I**SP | `LibraryService` exposes only the four use cases; repositories expose only the queries used. |
| **D**IP | Controllers depend on the `LibraryService` interface; logic depends on an injected `Clock`, not the system clock. |
| Constructor injection | `@RequiredArgsConstructor` on all beans; no `@Autowired` fields. |
| Immutability | DTOs are records; entity mutations are intent-named (`markBorrowed`, `markReturned`). |
