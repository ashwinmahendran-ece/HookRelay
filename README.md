# HookRelay

A fault-tolerant webhook delivery and retry engine built with **Java 21**, **Spring Boot 4.2.0**, **Spring Data JPA**, and **MySQL 8**.

HookRelay decouples synchronous event ingestion and fan-out from asynchronous outbound webhook delivery—using lease-based worker locking, HMAC-SHA256 payload signing, exponential backoff with jitter, immutable attempt logging, and dead-letter queue (DLQ) replay.

---

## Core Architecture & Data Model

HookRelay centers around four JPA entities:

* **`WebhookEndpoint` (`webhook_endpoints`):** Stores per-tenant subscriber destinations (`targetUrl`), server-generated signing secrets (`signingSecret`), active state (`active`), request timeout (`timeoutMs`), and retry limits (`maxAttempts`).
* **`WebhookEvent` (`webhook_events`):** Persists incoming events immutably (`id`, `tenantId`, `eventType`, `payloadJson`, `createdAt`) once per event before fan-out.
* **`DeliveryJob` (`delivery_jobs`):** Tracks delivery state (`PENDING`, `IN_PROGRESS`, `RETRY_SCHEDULED`, `DELIVERED`, `DEAD_LETTER`), attempt counters, scheduled retry timestamps (`nextAttemptAt`), worker lease ownership (`lockedBy`, `lockedUntil`), and `lastError` per active endpoint.
* **`DeliveryAttempt` (`delivery_attempts`):** Records an immutable audit entry for every outbound HTTP attempt (`attemptNumber`, `requestHeaders`, `responseStatus`, `latencyMs`, `outcome`, `errorMessage`, `attemptedAt`).

---

## Key Capabilities

* **Endpoint Registration:** Register subscriber endpoints with request validation, server-side ID and signing secret generation, and sensible defaults (`timeoutMs = 5000`, `maxAttempts = 6`).
* **Event Ingestion & Fan-Out:** Store events once and fan out independent delivery jobs to active endpoints for the matching tenant.
* **Lease-Based Concurrency & Crash Recovery:** Workers claim jobs conditionally (`IN_PROGRESS` with `lockedUntil`) to prevent duplicate processing, while expired leases allow recovery if a worker crashes.
* **HMAC-SHA256 Signing & Retries:** Sign payloads with each endpoint's `signingSecret`, log every attempt, and reschedule transient failures using exponential backoff with jitter.
* **Dead-Letter Queue (DLQ) & Replay:** Isolate non-retryable or retry-exhausted jobs in `DEAD_LETTER` and replay them back to `PENDING` once target endpoints recover.

---

## Tech Stack

* **Language:** Java 21
* **Framework:** Spring Boot 4.2.0 (Spring Web, Spring Data JPA, Jakarta Bean Validation)
* **Database:** MySQL 8
* **Build Tool:** Maven

---

## Local Setup

1. **Create a MySQL database** (for example, `hookrelay`).
2. **Configure datasource properties:** Keep local credentials out of version control by ignoring local property files and supplying your MySQL URL, username, and password locally or via environment variables.
3. **Build and run the application:**
   ```bash
   ./mvnw spring-boot:run
