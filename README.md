# Non-blocking stateless reactive hub

Aggregation hub on **WebFlux + WebClient** (Netty). After downstream success it **publishes the response to Kafka** (`acks=all`) for audit before returning.

Focus: **non-blocking, stateless concurrency** on the aggregation path (event-loop I/O, parallel HR+PM via `Mono.zip`), with reactive wait for the Kafka broker ack.

## Architecture

```mermaid
flowchart LR
  Client --> Hub["poc-employee-hub :8080"]
  Kafka[Kafka :9092]
  Hub --> HR["poc-human-resources :8081"]
  Hub --> PM["poc-project-management :8082"]
  Hub --> Leaves["poc-employee-leaves :8083"]
  Hub -->|"publish response audit"| Kafka
```

HR, PM, and Leaves are in-memory MVC mocks.

### Request flow

```mermaid
sequenceDiagram
  participant Client
  participant Hub
  participant Downstream as HR_PM_Leaves
  participant Kafka

  Client->>Hub: GET or POST
  Hub->>Downstream: WebClient calls
  Downstream-->>Hub: response body
  Hub->>Kafka: publish audit record with request + response
  Kafka-->>Hub: acks=all
  Hub-->>Client: 200/201 or mapped error
```

If Kafka publish fails after downstream succeeded → **502** `audit_publish_failed` (downstream side effects may already exist).

## Ports

| Component | Port |
|---|---|
| Hub | 8080 |
| Human Resources | 8081 |
| Project Management | 8082 |
| Employee Leaves | 8083 |
| Kafka | 9092 |

## Prerequisites

- **JDK 21** (full JDK with `javac`, not a JRE-only install), Maven 3.9+
- Docker Compose (Kafka)

If Maven fails with `release version 21 not supported`, it is using the wrong Java. Point both `java` and Maven at JDK 21:

```bash
export JAVA_HOME=/path/to/jdk-21   # must contain bin/javac
export PATH="$JAVA_HOME/bin:$PATH"
java -version    # should report 21
javac -version   # must succeed
mvn -v           # "Java version" should be 21
```

## Start

**1. Kafka**

```bash
docker compose up -d
```

**2. Build and apps**

```bash
mvn -DskipTests package
```

Four terminals (or `./scripts/start-apps.sh` after Compose is up):

```bash
mvn -pl poc-human-resources spring-boot:run
mvn -pl poc-project-management spring-boot:run
mvn -pl poc-employee-leaves spring-boot:run
mvn -pl poc-employee-hub spring-boot:run
```

## Teardown

```bash
pkill -f 'poc-human-resources|poc-project-management|poc-employee-leaves|poc-employee-hub'
docker compose down -v
mvn clean   # optional
```

## Seed employees

| Employee ID | Name |
|---|---|
| `11111111-1111-1111-1111-111111111111` | Ada Lovelace |
| `22222222-2222-2222-2222-222222222222` | Alan Turing |

## Curl examples

```bash
curl -s "http://localhost:8080/employees/11111111-1111-1111-1111-111111111111" | jq

curl -s -X POST "http://localhost:8080/employee-leaves" \
  -H "Content-Type: application/json" \
  -d '{
    "employeeId": "11111111-1111-1111-1111-111111111111",
    "leaveStartDate": "2026-12-20",
    "leaveEndDate": "2026-12-24"
  }' | jq
```

## Watch audit messages

```bash
docker compose exec kafka /kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:9092 \
  --topic hub.audit.responses \
  --from-beginning
```

## Error-handling behaviour

All error bodies use `{ "error": "...", "message": "..." }`.

### Downstream failures

The hub maps failures from HR, PM, or Leaves as follows:

| Downstream outcome | Hub HTTP | `error` |
|---|---|---|
| HTTP 404 (e.g. unknown employee) | **404** | `downstream_error` |
| Any other HTTP error (4xx/5xx), including Leaves validation failures | **502** | `downstream_error` |
| Connection refused / unreachable / I/O failure | **502** | `downstream_error` |

HR and PM are called in parallel (`Mono.zip`). If both fail, the client sees whichever error completes first. On leave create, Leaves is only called after HR+PM succeed; a Leaves failure still surfaces as above (404 → 404, otherwise 502).

### Kafka audit failures

| Failure | Hub HTTP | `error` |
|---|---|---|
| Publish fails, times out (10s), or broker unreachable after downstream succeeded | **502** | `audit_publish_failed` |

Flow is always **downstream → publish audit (request + response) → return**. Audit failure is client-visible even when the downstream write already committed.

### Hub / client-input failures

| Failure | Hub HTTP | `error` |
|---|---|---|
| Invalid request body (missing/null required fields on `POST /employee-leaves`) | **400** | `validation_error` |
| Unhandled exception inside the hub | **500** | `internal_error` |

### Success

| Operation | Hub HTTP |
|---|---|
| `GET /employees/{id}` | **200** |
| `POST /employee-leaves` | **201** |

```yaml
hub:
  audit:
    topic: hub.audit.responses
```

## Notes

- Hub is **stateless**: no session store; request state lives only in the reactive pipeline.
- Topic `hub.audit.responses` stores hub **request** and **response** (`EMPLOYEE_RETRIEVED`, `LEAVE_CREATED`).
- Kafka send uses `KafkaTemplate` completed via `Mono.fromFuture` (no blocking wait on the Netty event loop); response is still gated on `acks=all`.
- Leave create enriches from HR+PM (in parallel), then POSTs to Leaves.
- Downstream mocks remain blocking servlet apps; only the hub aggregation and audit wait are reactive.
