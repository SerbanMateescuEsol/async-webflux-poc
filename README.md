# Non-blocking stateless reactive hub

Aggregation hub on **WebFlux + WebClient** (Netty).

Focus: **non-blocking, stateless concurrency** on the aggregation path (event-loop I/O, parallel HR+PM via `Mono.zip`).

## Architecture

```mermaid
flowchart LR
  Client --> Hub["poc-employee-hub :8080"]
  Hub --> HR["poc-human-resources :8081"]
  Hub --> PM["poc-project-management :8082"]
  Hub --> Leaves["poc-employee-leaves :8083"]
```

HR, PM, and Leaves are in-memory MVC mocks.

## Ports

| Component | Port |
|---|---|
| Hub | 8080 |
| Human Resources | 8081 |
| Project Management | 8082 |
| Employee Leaves | 8083 |

## Prerequisites

- Java 21, Maven 3.9+

## Start

```bash
mvn -DskipTests package
```

Four terminals (or `./scripts/start-apps.sh`):

```bash
mvn -pl poc-human-resources spring-boot:run
mvn -pl poc-project-management spring-boot:run
mvn -pl poc-employee-leaves spring-boot:run
mvn -pl poc-employee-hub spring-boot:run
```

## Teardown

```bash
pkill -f 'poc-human-resources|poc-project-management|poc-employee-leaves|poc-employee-hub'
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

## Notes

- Hub is **stateless**: no session store; request state lives only in the reactive pipeline.
- Leave create still enriches from HR+PM (in parallel), then POSTs to Leaves.
- Downstream mocks remain blocking servlet apps; only the hub aggregation path is reactive.
