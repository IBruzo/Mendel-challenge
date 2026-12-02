# Mendel Transactions Service

In-memory RESTful microservice built with **Java 21** and **Spring Boot 3** to store transactions, query transaction IDs by type, and calculate transitive sums across linked `parent_id` chains — with **no SQL database**, full **OpenAPI 3 / Swagger UI** documentation, and **Docker** support.

## Tech Stack

- **Java 21 (LTS)** & **Spring Boot 3.4.5**
- **Maven 3.9+**
- **Springdoc OpenAPI (`springdoc-openapi-starter-webmvc-ui` 2.8.6)** for interactive Swagger UI
- **JUnit 5**, **AssertJ**, **Spring MockMvc** for unit and integration tests
- **Docker** (multi-stage build with slim `eclipse-temurin:21-jre-alpine` runtime) & **Docker Compose**

---

## Installation & Running

### Option 1: Docker Compose (Recommended — zero local Java/Maven setup)

Requires [Docker](https://docs.docker.com/get-docker/).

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

### Option 2: Run Locally (Java 21 + Maven)

Prerequisites:
- **JDK 21+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)

```bash
mvn test                # Run unit & integration test suite
mvn spring-boot:run     # Start the service on http://localhost:8080
```

Verify the service is up:

```bash
curl http://localhost:8080/health
# {"status":"ok","message":"Hello from Mendel Transactions Service"}
```

---

## Interactive API Documentation (Swagger UI)

Once the service is running (locally or in Docker), open:

- **Swagger UI**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **OpenAPI 3 JSON Spec**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

You can inspect schemas, validation constraints, error responses, and execute every endpoint directly from the browser via **Try it out**.

---

## API Reference

| Method | Endpoint | Description | Success Response |
| :--- | :--- | :--- | :--- |
| `PUT` | `/transactions/{transaction_id}` | Create or update (upsert) a transaction | `200 OK` `{"status":"ok"}` |
| `GET` | `/transactions/types/{type}` | List all transaction IDs matching `type` | `200 OK` `[10, 11]` (or `[]`) |
| `GET` | `/transactions/sum/{transaction_id}` | Transitive sum of `transaction_id` and all linked descendants | `200 OK` `{"sum":20000}` |
| `GET` | `/health` | Service health check | `200 OK` `{"status":"ok",...}` |

### Example Walkthrough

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

### Error Handling (`ProblemDetail`)

All errors return standard Spring Boot 3 `application/problem+json` payloads:

| Condition | HTTP Status | `title` |
| :--- | :---: | :--- |
| Missing `amount` or blank `type` | `400` | `Validation Error` |
| Self-reference (`id == parent_id`) or cycle (`A -> B -> A`) | `400` | `Cyclic Transaction Reference` |
| Malformed JSON body | `400` | `Malformed Request Body` |
| Non-numeric path parameter | `400` | `Invalid Path Parameter` |
| Unknown `transaction_id` on `/transactions/sum/{id}` | `404` | `Transaction Not Found` |

---

## Architecture

Clean layered architecture applying **SOLID** principles (`controller` -> `service` -> `repository` -> `model`):

- `controller/` — REST endpoints, DTOs, OpenAPI annotations, and global error handling (`ProblemDetail`).
- `service/` — Business logic orchestration (`TransactionService`).
- `repository/` — `TransactionRepository` interface (DIP) and thread-safe in-memory implementation (`InMemoryTransactionRepository`).
- `model/` — Pure domain record (`Transaction`).
- `exception/` — Domain exceptions (`CyclicTransactionException`, `TransactionNotFoundException`).

---

## Testing

The project is developed incrementally with **TDD** and covers both unit tests (repository graph/index invariants, 10k-node deep chain) and full Spring Boot HTTP integration tests (`MockMvc` + `@DirtiesContext`):

```bash
mvn test
```
