# Library Management API

A production-style REST API to manage a book catalog and member borrowing,
built with **Java 21** and **Spring Boot 3**.

## Tech stack

Java 21 · Spring Boot 3.3 · Spring Web · Spring Data JPA · Spring Validation ·
Lombok · MapStruct · H2 · JUnit 5 · Mockito · JaCoCo · springdoc OpenAPI.

## Architecture

Layered architecture with strict separation of concerns and constructor
injection throughout (no field injection):

```
controller  →  HTTP boundary, validation, status codes
service     →  use cases & business rules (interface + impl)
repository  →  Spring Data JPA persistence
entity      →  JPA domain model
dto         →  request/response records (API contract)
mapper      →  MapStruct entity <-> DTO mapping
exception   →  domain exceptions + @RestControllerAdvice
config      →  Clock & OpenAPI beans
```

### Domain model & relationships

- `Book` — catalog item with a unique `isbn` and an `available` flag, guarded by
  an optimistic-lock `@Version`.
- `User` — a member; `@OneToMany` to its transactions.
- `BorrowTransaction` — ledger row; `@ManyToOne` to both `User` and `Book`, with
  `borrowDate`, `returnDate`, and a `BORROWED`/`RETURNED` status.

Indexes: unique on `books.isbn`, plus `books.available`, `borrow_transactions`
on `user_id`, `book_id`, and the composite `(book_id, status)` used to find the
single open loan for a book.

### Key design decisions

- **Single physical copy per book.** Borrowing flips `available` to `false`; the
  `@Version` column makes two concurrent borrows fail rather than double-lend.
- **Return authorization.** A book can only be returned by the member who holds
  the open transaction.
- **Injected `Clock`.** Timestamps come from a `Clock` bean, so tests assert on a
  fixed instant deterministically.
- **DTOs as records.** The API contract never leaks JPA entities.

## Running

```bash
mvn spring-boot:run
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI doc: http://localhost:8080/v3/api-docs
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:librarydb`)

Members `id=1` (Alice) and `id=2` (Bob) are seeded at startup.

## API

| Method | Path                                   | Description                       |
|--------|----------------------------------------|-----------------------------------|
| POST   | `/api/v1/books`                        | Add a book to the catalog         |
| POST   | `/api/v1/books/{bookId}/borrow`        | Borrow a book (`{ "userId": 1 }`) |
| POST   | `/api/v1/books/{bookId}/return`        | Return a book (`{ "userId": 1 }`) |
| GET    | `/api/v1/users/{userId}/borrowed-books`| List a user's borrowed books      |

### Example

```bash
# Add a book
curl -X POST localhost:8080/api/v1/books \
  -H 'Content-Type: application/json' \
  -d '{"title":"Clean Code","author":"Robert C. Martin","isbn":"9780132350884"}'

# Borrow it as Alice (userId=1)
curl -X POST localhost:8080/api/v1/books/1/borrow \
  -H 'Content-Type: application/json' -d '{"userId":1}'

# List Alice's borrowed books
curl localhost:8080/api/v1/users/1/borrowed-books

# Return it
curl -X POST localhost:8080/api/v1/books/1/return \
  -H 'Content-Type: application/json' -d '{"userId":1}'
```

## Testing & coverage

```bash
mvn verify
```

- `src/test/java/.../unit` — `LibraryServiceImplTest` (business rules in
  isolation with Mockito and a fixed `Clock`) and `GlobalExceptionHandlerTest`
  (error mapping).
- `src/test/java/.../integration` — `LibraryApiIT`: full HTTP → JPA → H2 flow
  via `MockMvc`, including the failure paths.
- JaCoCo report at `target/site/jacoco/index.html`. The build **fails below 100%
  line and branch coverage** on business code (entities, DTOs, config, generated
  MapStruct impls, and the bootstrap class are excluded).

## Error model

All failures return a consistent envelope:

```json
{
  "timestamp": "2026-06-24T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Book is not available for borrowing: id=1",
  "path": "/api/v1/books/1/borrow",
  "details": []
}
```

| Condition                         | Status |
|-----------------------------------|--------|
| Validation failure                | 400    |
| Malformed JSON body               | 400    |
| Unknown book / user               | 404    |
| Duplicate ISBN                    | 409    |
| Book unavailable / not borrowed   | 409    |
| Concurrent modification           | 409    |
| Unexpected error                  | 500    |
