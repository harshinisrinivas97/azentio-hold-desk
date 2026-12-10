# Hold Desk — Sanctions screening and four-eyes release

Java 17 / Spring Boot 3.4.5 REST service for synthetic corporate-payment screening. No real sanctions data, external services, database or authentication infrastructure is used.

## Build and test

Prerequisites: JDK 17+, Git, and (for first-time wrapper bootstrap) network access, curl/unzip on Linux or PowerShell on Windows. The committed lightweight distribution-only wrapper downloads Maven 3.9.9 once. Resolve dependencies first with `./mvnw clean verify` (Windows: `.\mvnw.cmd clean verify`).

**Single offline build/test command (after Maven and dependency resolution):**

```sh
./mvnw -o clean verify
```

Windows: `.\mvnw.cmd -o clean verify`. A completely fresh offline container must be preloaded with the Maven distribution and dependencies. No runtime or test network calls are made by the application. The wrapper is a custom distribution bootstrap, not the official Apache wrapper scripts. To replace it with the official wrapper after Maven is available, run `./mvnw wrapper:wrapper -Dmaven=3.9.9` and commit the generated files.

Run locally: `./mvnw spring-boot:run` or `java -jar target/hold-desk-1.0.0.jar` after verify. Default port 8080.

## Configuration

| Property | Default | Purpose |
|---|---|---|
| screening.sanctions-fixture-path | classpath:sanctions.json | Synthetic JSON resource loaded at startup |
| screening.high-risk-countries | XZ, XY | Fictional high-risk codes |

Override in application.yml or a Spring profile. Tests activate `test` profile with explicit fixture and country settings. Fixture contains 25 synthetic entries. No country codes represent actual sanctions policy.

## Architecture

```mermaid
flowchart TD
 Controller --> PaymentService
 PaymentService --> ScreeningService
 ScreeningService --> Fixture[Immutable name and alias index]
 PaymentService --> PaymentRepository
 PaymentRepository --> Aggregate[Payment aggregate and audit history]
```

Controller validates requests; service orchestrates; screening builds an immutable normalized-name index at startup; repository stores aggregates in a ConcurrentHashMap. Domain methods enforce workflow and append audit entries. Responses are immutable snapshots.

## API

| Method | Path | Success |
|---|---|---|
| POST | /api/payments | 201 |
| GET | /api/payments/{paymentId} | 200 |
| GET | /api/payments?status=HELD | 200 |
| POST | /api/payments/{paymentId}/review | 200 |
| POST | /api/payments/{paymentId}/release | 200 |
| GET | /api/payments/{paymentId}/audit | 200 |

Example (bash; use curl.exe on Windows with appropriate quoting):

```sh
curl -i -X POST http://localhost:8080/api/payments -H 'Content-Type: application/json' -d '{"paymentId":"PAY-001","debtorAccount":"ACC-001","creditorName":"Orion Trading Ltd","creditorCountry":"IN","amount":50000,"currency":"INR"}'
curl -i http://localhost:8080/api/payments/PAY-001
curl -i 'http://localhost:8080/api/payments?status=HELD'
curl -i -X POST http://localhost:8080/api/payments/PAY-001/review -H 'X-Analyst-Id: A' -H 'Content-Type: application/json' -d '{"decision":"APPROVE_RELEASE","note":"Synthetic review"}'
curl -i -X POST http://localhost:8080/api/payments/PAY-001/release -H 'X-Analyst-Id: A'
curl -i -X POST http://localhost:8080/api/payments/PAY-001/release -H 'X-Analyst-Id: B'
curl -i http://localhost:8080/api/payments/PAY-001/audit
```

Expected sequence: HELD with SANCTIONS_NAME_MATCH and SAN-001; review stays HELD; same analyst release returns 403; B releases successfully; audit contains four entries. For CONFIRM_HOLD use that decision instead of APPROVE_RELEASE on a new held payment.

## Screening rules

Normalize names and aliases using Locale.ROOT lowercase and removal of punctuation and whitespace. Exact normalized name or alias match takes precedence over country risk. A match returns HELD/SANCTIONS_NAME_MATCH with list ID. Otherwise a configured high-risk country returns HELD/HIGH_RISK_COUNTRY; all other payments are CLEARED/NO_MATCH. Country matching is case-insensitive. Lookup is average O(1) after normalization. Ambiguous normalized names across list IDs fail startup.

## State machine

```mermaid
stateDiagram-v2
 [*] --> CLEARED: Clean screening
 [*] --> HELD: Screening hit
 HELD --> HELD: APPROVE_RELEASE (record maker)
 HELD --> HELD_CONFIRMED: CONFIRM_HOLD
 HELD --> RELEASED: Prior approval and different checker
```

CLEARED, HELD_CONFIRMED and RELEASED cannot be reviewed or released. A held payment can be reviewed once; repeated review is rejected to prevent maker replacement. Release requires prior APPROVE_RELEASE and a different analyst. Original screening reason remains unchanged after workflow transitions.

## Audit schema

Each immutable entry has timestamp (UTC Instant), analystId, action (SCREEN, REVIEW, CONFIRM_HOLD, RELEASE), fromStatus, toStatus, outcome (ACCEPTED/REJECTED), reason, note and matchedListId. Initial screening uses SYSTEM and null fromStatus. Rejected transitions retain the current state in both status fields. Audit is appended under the same per-payment monitor as the state change; chronological insertion order is preserved even if the clock moves backwards. Missing analyst on an otherwise valid request for an existing payment is audited with null identity. Malformed requests rejected before domain processing and unknown IDs do not create payment audit records. Duplicate intake never creates a second persisted audit entry.

## Errors

Structured JSON: `{"status":403,"code":"SAME_ANALYST_RELEASE","message":"Releasing analyst must differ from reviewing analyst","path":"/api/payments/PAY-001/release","fieldErrors":{}}`.

400: invalid input or missing/blank analyst; 403: same analyst release; 404: unknown ID; 409: duplicate ID or illegal state transition. All required fields are validated; amount must be positive (additional assumption). Analyst IDs are trimmed and case-sensitive. Unknown payment lookup precedes analyst validation for otherwise valid requests.

## Concurrency and trade-offs

Atomic putIfAbsent publishes a fully constructed payment with its initial audit. Per-payment synchronization makes review/release validation, mutation and audit append atomic and allows unrelated payments to proceed concurrently. Immutable snapshots prevent external mutation. The held queue is a weakly consistent snapshot across payments, sorted by descending createdAt and paymentId for ties. No global lock or distributed coordination is needed for a single instance.

## Tests

JUnit 5 / MockMvc tests cover exact and alias matches, country risk, clean payment, precedence, duplicate IDs, held queue filtering and ordering, validation, retrieval, successful release, same-analyst rejection and chronological audit, missing review, confirmed hold, missing analyst, cleared review rejection and unknown IDs. Additional concurrency tests cover atomic insertion and concurrent release.

## Limitations and assumptions

- All payments and audit entries are in memory and **are lost on restart**. Memory grows with traffic; no retention or pagination is implemented.
- Analyst identity is supplied by the caller; no real authentication or authorization is provided. Production would require verified identities, durable transactional persistence, and tamper-resistant audit.
- NO_MATCH, positive amount validation, single review and case-sensitive analyst IDs are design assumptions.
- No real payment transfer occurs. Optional LLM summary and account masking are not implemented.
- Build verification: source was prepared in an environment without Maven or dependency downloads; run the build and tests locally before submission.
