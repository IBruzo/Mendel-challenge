# Mendel Transactions Service

In-memory REST service built with Java 21 and Spring Boot 3. It stores transactions without a SQL database, lists transaction IDs by type, and calculates transitive sums across linked `parent_id` chains.

## Tech stack

- Java 21 and Spring Boot 3.4.5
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
| `GET` | `/health` | Service health check | `200 OK` `{"status":"ok"}` |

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

All errors return Spring Boot 3 `application/problem+json` payloads:

| Condition | HTTP status | `title` |
| :--- | :---: | :--- |
| Missing `amount` or blank `type` | `400` | `Validation Error` |
| Self-reference (`id == parent_id`) or cycle (`A -> B -> A`) | `400` | `Cyclic Transaction Reference` |
| Malformed JSON body | `400` | `Malformed Request Body` |
| Non-numeric path parameter | `400` | `Invalid Path Parameter` |
| Unknown `transaction_id` on `/transactions/sum/{id}` | `404` | `Transaction Not Found` |

## Package layout

Requests flow through `controller` -> `service` -> `repository` -> `model`:

- `controller/`: REST endpoints, DTOs, OpenAPI annotations, and global error handling (`ProblemDetail`).
- `service/`: Transaction orchestration (`TransactionService`).
- `repository/`: `TransactionRepository` interface and thread-safe in-memory implementation (`InMemoryTransactionRepository`).
- `model/`: Domain record (`Transaction`).
- `exception/`: Domain exceptions (`CyclicTransactionException`, `TransactionNotFoundException`).

## Testing

Unit tests cover repository graph and index invariants (including a 10,000-node chain). Integration tests exercise the HTTP endpoints through `MockMvc`.

```bash
mvn test
```
