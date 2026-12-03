# Mendel Transactions Service

In-memory REST service built with Java 21 and Spring Boot 3. It stores transactions without a SQL database, lists transaction IDs by type, and calculates transitive sums across linked `parent_id` chains.

## Tech stack

- Java 21 and Spring Boot 3.4.5
- Spring Boot Actuator (health probes, info, and metrics)
- Maven 3.9+
- Springdoc OpenAPI (`springdoc-openapi-starter-webmvc-ui` 2.8.6) for Swagger UI
- JUnit 5, AssertJ, and Spring MockMvc
- Docker (multi-stage build on `eclipse-temurin:21-jre-alpine`) and Docker Compose

## Installation and running

### Option 1: Docker Compose (recommended)

Requires [Docker](https://docs.docker.com/get-docker/), with no local Java or Maven setup.

```bash
docker compose up --build -d
```

Useful commands:

```bash
docker compose logs -f      # Follow service logs
docker compose down         # Stop and remove container
```

Or with standalone Docker:

```bash
docker build -t mendel-transactions .
docker run -p 8080:8080 mendel-transactions
```

### Option 2: Run locally (Java 21 and Maven)

Prerequisites:
- JDK 21+ (`java -version`)
- Apache Maven 3.9+ (`mvn -version`)

```bash
mvn test                # Run unit and integration tests
mvn spring-boot:run     # Start the service on http://localhost:8080
```

Verify the service is up:

```bash
curl http://localhost:8080/health
# {"status":"ok"}
```

## API documentation (Swagger UI)

Once the service is running, open:

- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI 3 JSON spec: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

You can inspect schemas, validation constraints, and error responses, or call endpoints directly from the browser.

## API reference

| Method | Endpoint | Description | Success response |
| :--- | :--- | :--- | :--- |
| `PUT` | `/transactions/{transaction_id}` | Create or update (upsert) a transaction | `200 OK` `{"status":"ok"}` |
| `GET` | `/transactions/types/{type}` | List all transaction IDs matching `type` | `200 OK` `[10, 11]` (or `[]`) |
| `GET` | `/transactions/sum/{transaction_id}` | Transitive sum of `transaction_id` and all linked descendants | `200 OK` `{"sum":20000}` |
| `GET` | `/health` | Lightweight application health check | `200 OK` `{"status":"ok"}` |
| `GET` | `/actuator/health` | Spring Boot Actuator probes for container liveness/readiness (also `/liveness`, `/readiness`, `/info`, `/metrics`) | `200 OK` `{"status":"UP",...}` |

`/health` provides a minimal application check (`{"status":"ok"}`), while Actuator exposes `health` (with details and `/liveness`/`/readiness` probes), `info`, and `metrics` without authentication for local inspection and container readiness checks. Lock Actuator endpoints down or move them to a management port before deploying to production.

### Example walkthrough

```bash
curl -X PUT http://localhost:8080/transactions/10 \
  -H "Content-Type: application/json" \
  -d '{"amount": 5000, "type": "cars"}'
# {"status":"ok"}

curl -X PUT http://localhost:8080/transactions/11 \
  -H "Content-Type: application/json" \
  -d '{"amount": 10000, "type": "shopping", "parent_id": 10}'
# {"status":"ok"}

curl -X PUT http://localhost:8080/transactions/12 \
  -H "Content-Type: application/json" \
  -d '{"amount": 5000, "type": "shopping", "parent_id": 11}'
# {"status":"ok"}

curl http://localhost:8080/transactions/types/cars
# [10]

curl http://localhost:8080/transactions/types/shopping
# [11,12]

curl http://localhost:8080/transactions/sum/10
# {"sum":20000}

curl http://localhost:8080/transactions/sum/11
# {"sum":15000}
```

### Error handling (`ProblemDetail`)

All errors, including Spring MVC framework errors (`spring.mvc.problemdetails.enabled=true`), return RFC 7807 `application/problem+json` payloads:

| Condition | HTTP status | `title` |
| :--- | :---: | :--- |
| Missing/out-of-range `amount` or blank/overlong `type` | `400` | `Validation Error` |
| Self-reference (`id == parent_id`) or cycle (`A -> B -> A`) | `400` | `Cyclic Transaction Reference` |
| Unknown JSON field (for example, `parentId` instead of `parent_id`) | `400` | `Unknown Request Field` |
| Malformed JSON body | `400` | `Malformed Request Body` |
| Non-numeric path parameter | `400` | `Invalid Path Parameter` |
| Unknown `transaction_id` on `/transactions/sum/{transaction_id}` | `404` | `Transaction Not Found` |
| Unsupported HTTP method or media type | `405` / `415` | Standard Spring `ProblemDetail` title |

## Design decisions and tradeoffs

- **Materialized subtree sums.** `InMemoryTransactionRepository` updates `subtreeSumById` on every write, so `GET /transactions/sum/{transaction_id}` runs in `O(1)` time. Writes walk the ancestor chain in `O(D)` time, where `D` is tree depth, which favors read-heavy shallow trees over deep write-heavy chains. Out-of-order children accumulate into a phantom entry in `subtreeSumById` until the parent transaction arrives. Zero totals are evicted from `subtreeSumById`, and `transactionsById.containsKey(id)` distinguishes an existing zero-sum transaction from a missing ID.
- **Exact decimal precision.** Amounts use `BigDecimal` instead of `double` to prevent binary floating-point rounding drift (such as `0.1 + 0.2`), bounded by `@Digits(integer = 30, fraction = 10)` so extreme scientific exponents cannot exhaust CPU or memory.
- **Upserts and out-of-order parents.** `PUT /transactions/{transaction_id}` creates or overwrites a transaction, reindexes `type` only when it changes, allows children to arrive before their parent, and rejects self-references or cycles without mutating existing state.
- **Concurrency and storage scope.** A single `ReentrantReadWriteLock` guards the in-memory maps. Data is volatile, unbounded in heap, and local to one JVM instance, matching the single-node in-memory scope of the challenge. Horizontal scaling would require moving state to a shared non-SQL store such as Redis or a graph database.
- **Isolated integration tests.** `TransactionControllerIntegrationTest` resets the Spring context via `@DirtiesContext` before each test method to keep production repository code free of test-only reset hooks, trading test runtime for strict isolation.

## Package layout

Requests flow through `controller` -> `service` -> `repository` -> `model`:

- `controller/`: REST endpoints, DTOs, OpenAPI annotations, and global error handling (`ProblemDetail`).
- `service/`: Transaction orchestration (`TransactionService`).
- `repository/`: `TransactionRepository` interface and thread-safe in-memory implementation (`InMemoryTransactionRepository`).
- `model/`: Domain record (`Transaction`).
- `exception/`: Domain exceptions (`CyclicTransactionException`, `TransactionNotFoundException`).

## Testing

Unit tests cover model validation, service delegation, and repository invariants (branching trees, same-tree reparenting, out-of-order cycles, zero-sum subtrees, concurrent reads and writes, and a 10,000-node chain). Integration tests exercise the HTTP endpoints, `ProblemDetail` payloads, Actuator probes, and `/v3/api-docs` through `MockMvc`.

```bash
mvn test
```

## AI-assisted development workflow

Development followed a structured AI-assisted workflow built around **pstack** and a project-local **verification skill**, keeping every change small, auditable, and proven against the running service:

- **pstack workflow and principles.** Used `pstack` skills for design review, adversarial edge-case checking, tradeoff analysis, and incremental refactoring—enforcing boundary validation, minimal abstractions, and clear commit boundaries rather than unreviewed bulk generation.
- **Automated verification skill.** Paired unit and `MockMvc` tests with a local end-to-end verification skill (gitignored along with its run artifacts) that runs two gates before each milestone:
  - **Static architecture and hygiene checks:** validates the allowed package layout (`controller`, `service`, `repository`, `model`, `exception`), strict layer import direction, exception placement, absence of SQL/JPA/JDBC dependencies in `pom.xml`, and comment-free Java code.
  - **Isolated live HTTP checks:** builds the executable JAR, boots an isolated instance on a dedicated port, verifies readiness, drives real HTTP requests (following every `PUT` mutation with `GET` reads), records request/response proof artifacts, and tears down only the spawned process.
