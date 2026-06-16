# Feature Flags Service

A production-ready REST API for managing and evaluating feature flags, built with
**Java 21**, **Spring Boot 3**, **PostgreSQL** (Spring Data JPA + Flyway), and
**Caffeine** for in-memory caching.

It supports rule-based targeting (by subscription tier, region, user id), deterministic
percentage rollouts, a read-through cache with explicit invalidation on writes, strict
request validation, and graceful degradation when the database is unavailable.

---

## Table of contents

- [Features](#features)
- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Quick start](#quick-start)
- [Configuration](#configuration)
- [Data model](#data-model)
- [API reference](#api-reference)
- [Evaluation semantics](#evaluation-semantics)
- [Percentage rollouts](#percentage-rollouts)
- [Caching & invalidation](#caching--invalidation)
- [Graceful degradation](#graceful-degradation)
- [Testing](#testing)
- [CI](#ci)
- [Project layout](#project-layout)

---

## Features

- **CRUD** for feature flags (`name`, `description`, `defaultState`, `enabled`, `rules`).
- **Evaluation endpoint** that resolves ON/OFF for a user context (`userId`,
  `subscriptionTier`, `region`) against ordered rules, falling back to the default state.
- **Rule conditions** with `EQUALS` / `NOT_EQUALS` / `IN` / `NOT_IN` operators
  (case-insensitive).
- **Deterministic percentage rollouts** — the same user always gets the same answer,
  using a SHA-256 hash of `flagName:userId`.
- **In-memory cache** (Caffeine) so evaluations don't hit Postgres on every request,
  with **explicit invalidation** on every create/update/delete.
- **Strict validation** with a consistent JSON error envelope.
- **Graceful fallback** to the last-known cached definition (or fail-closed `OFF`) when
  the database is unavailable.
- **Flyway migrations** for schema + seed data.
- **Unit tests** for the evaluation rule logic and cache invalidation.
- **GitHub Actions CI** (lint + test + package).

---

## Architecture

Request lifecycle through the cache and storage layers:

```mermaid
flowchart TD
    Client([Client])
    subgraph API["Spring Boot Service"]
        EC[EvaluationController]
        FC[FlagController]
        ES[EvaluationService]
        FS[FlagService]
        CACHE[FlagCacheService<br/>Caffeine cache]
        ENGINE[EvaluationEngine<br/>rules + rollout]
        REPO[FlagRepository<br/>Spring Data JPA]
    end
    DB[(PostgreSQL)]

    Client -- "POST /flags/{name}/evaluate" --> EC
    EC --> ES
    ES --> CACHE
    CACHE -- "cache HIT" --> ENGINE
    CACHE -- "cache MISS" --> REPO
    REPO --> DB
    DB -- "flag + rules" --> REPO
    REPO -- "snapshot" --> CACHE
    ENGINE -- "ON / OFF + reason" --> ES --> EC --> Client

    Client -- "POST/PUT/DELETE /flags" --> FC
    FC --> FS
    FS -- "persist" --> REPO
    FS -- "invalidate(name)" --> CACHE
```

Evaluation read path (ASCII):

```
            ┌──────────────────────────────────────────────────────────────┐
            │                     EvaluationService                         │
 request ──▶│                                                                │
            │   1. normalise context (userId, tier, region)                 │
            │   2. cache.get(name) ──┬── HIT ─────────────▶ EvaluationEngine │──▶ ON/OFF
            │                        │                                       │
            │                        └── MISS ─▶ Repository ─▶ PostgreSQL    │
            │                                       │                        │
            │                                  (store snapshot in cache)     │
            │                                                                │
            │   DB error on MISS ─▶ peek stale cache ─▶ serve, else OFF      │
            └──────────────────────────────────────────────────────────────┘

 write path:  FlagService.create/update/delete ─▶ Repository ─▶ PostgreSQL
                                               └─▶ cache.invalidate(name)
```

---

## Tech stack

| Concern         | Choice                                  |
|-----------------|-----------------------------------------|
| Language        | Java 21                                 |
| Framework       | Spring Boot 3.3 (Web, Data JPA, Validation, Cache, Actuator) |
| Database        | PostgreSQL 16                           |
| Migrations      | Flyway                                  |
| Cache           | Caffeine                                |
| Build           | Maven (wrapper included)                |
| Tests           | JUnit 5, Mockito, AssertJ               |
| Lint            | Checkstyle                              |

---

## Quick start

### Prerequisites

- JDK 21
- Docker (for PostgreSQL) — or a local PostgreSQL instance

### 1. Start PostgreSQL

```bash
docker compose up -d postgres
```

This starts Postgres on `localhost:5432` with database/user/password all set to
`featureflags`.

### 2. Run the service

```bash
./mvnw spring-boot:run
```

On startup, Flyway applies the schema and seeds an example flag named `new-checkout`.
The API is available at `http://localhost:8080`.

> Prefer containers? `docker compose --profile app up --build` runs Postgres **and** the app.

### 3. Try it

```bash
# Evaluate the seeded flag for a premium user
curl -s -X POST http://localhost:8080/api/v1/flags/new-checkout/evaluate \
  -H 'Content-Type: application/json' \
  -d '{"userId":"u-123","subscriptionTier":"PREMIUM","region":"US"}' | jq
```

---

## Configuration

All settings have sensible defaults and can be overridden via environment variables:

| Variable        | Default                                          | Description                  |
|-----------------|--------------------------------------------------|------------------------------|
| `DB_URL`        | `jdbc:postgresql://localhost:5432/featureflags`  | JDBC URL                     |
| `DB_USERNAME`   | `featureflags`                                   | DB user                      |
| `DB_PASSWORD`   | `featureflags`                                   | DB password                  |
| `DB_POOL_SIZE`  | `10`                                             | Hikari max pool size         |
| `SERVER_PORT`   | `8080`                                           | HTTP port                    |

Cache tuning (in `application.yml` under `feature-flags.cache`):

- `maximum-size` (default `10000`) — max cached flag definitions.
- `ttl-minutes` (default `10`) — safety-net TTL; correctness comes from explicit
  invalidation, not expiry.

---

## Data model

A **flag** has a name, a default state, an `enabled` kill-switch, and an ordered list of
**rules**. Each rule has a `priority` (lower = evaluated first), a resulting `state`, an
optional `rolloutPercentage`, and a list of **conditions**. A rule matches when **all** of
its conditions match the context (AND semantics) and, if a rollout is set, the user falls
inside the rollout bucket.

```
flags ──< rules ──< rule_conditions ──< rule_condition_values
```

See [`V1__init_feature_flags.sql`](src/main/resources/db/migration/V1__init_feature_flags.sql).

---

## API reference

Base path: `/api/v1/flags`

| Method   | Path                       | Description                  |
|----------|----------------------------|------------------------------|
| `GET`    | `/`                        | List all flags               |
| `GET`    | `/{name}`                  | Get one flag                 |
| `POST`   | `/`                        | Create a flag                |
| `PUT`    | `/{name}`                  | Update a flag (replaces rules)|
| `DELETE` | `/{name}`                  | Delete a flag                |
| `POST`   | `/{name}/evaluate`         | Evaluate a flag for a context|

Health: `GET /actuator/health`, cache stats: `GET /actuator/caches`.

### Create a flag

`POST /api/v1/flags`

```json
{
  "name": "new-dashboard",
  "description": "Roll out the redesigned dashboard",
  "defaultState": "OFF",
  "enabled": true,
  "rules": [
    {
      "priority": 10,
      "description": "Always on for enterprise customers",
      "state": "ON",
      "conditions": [
        { "attribute": "SUBSCRIPTION_TIER", "operator": "IN", "values": ["ENTERPRISE"] }
      ]
    },
    {
      "priority": 20,
      "description": "30% rollout to EU users",
      "state": "ON",
      "rolloutPercentage": 30,
      "conditions": [
        { "attribute": "REGION", "operator": "EQUALS", "values": ["EU"] }
      ]
    }
  ]
}
```

Response `201 Created`:

```json
{
  "id": "a3f1c0de-1234-4abc-9def-0123456789ab",
  "name": "new-dashboard",
  "description": "Roll out the redesigned dashboard",
  "defaultState": "OFF",
  "enabled": true,
  "rules": [
    {
      "priority": 10,
      "description": "Always on for enterprise customers",
      "state": "ON",
      "rolloutPercentage": null,
      "conditions": [
        { "attribute": "SUBSCRIPTION_TIER", "operator": "IN", "values": ["ENTERPRISE"] }
      ]
    },
    {
      "priority": 20,
      "description": "30% rollout to EU users",
      "state": "ON",
      "rolloutPercentage": 30,
      "conditions": [
        { "attribute": "REGION", "operator": "EQUALS", "values": ["EU"] }
      ]
    }
  ],
  "version": 0,
  "createdAt": "2026-06-16T17:30:00Z",
  "updatedAt": "2026-06-16T17:30:00Z"
}
```

### Evaluate a flag

`POST /api/v1/flags/new-dashboard/evaluate`

Request:

```json
{
  "userId": "user-42",
  "subscriptionTier": "ENTERPRISE",
  "region": "US"
}
```

Response `200 OK`:

```json
{
  "flag": "new-dashboard",
  "enabled": true,
  "state": "ON",
  "reason": "RULE_MATCH",
  "detail": "Matched rule with priority 10 (Always on for enterprise customers)"
}
```

A user who matches no rule gets the default:

```json
{
  "flag": "new-dashboard",
  "enabled": false,
  "state": "OFF",
  "reason": "DEFAULT",
  "detail": "No rule matched; using default state"
}
```

`reason` is one of: `RULE_MATCH`, `DEFAULT`, `FLAG_DISABLED`,
`FALLBACK_STALE_CACHE`, `FALLBACK_DB_UNAVAILABLE`.

### Validation errors

Invalid payloads return `400` with field-level detail:

```json
{
  "timestamp": "2026-06-16T17:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/v1/flags/new-dashboard/evaluate",
  "violations": [
    { "field": "userId", "message": "userId is required" }
  ]
}
```

Other error shapes: `404` (flag not found), `409` (duplicate name).

---

## Evaluation semantics

Resolution order for a flag:

1. If the flag is **disabled** (kill-switch), return `OFF` (`FLAG_DISABLED`).
2. Walk rules in **ascending `priority`**; the **first** rule whose conditions all match
   (and whose rollout the user is inside, if configured) wins (`RULE_MATCH`).
3. If no rule matches, return the flag's **default state** (`DEFAULT`).

String comparisons are case-insensitive. A rule with no conditions is an unconditional
override (useful as a catch-all when combined with priority).

---

## Percentage rollouts

Rollouts are **deterministic** and **stable**:

- Bucket = `SHA-256(flagName + ":" + userId)` reduced to `[0, 100)`.
- A user is in the rollout when `bucket < rolloutPercentage`.
- The flag name is mixed into the hash so two flags at the same percentage don't expose
  the identical cohort.
- `0%` never matches; `100%` always matches.

Because the bucket is a pure function of `(flagName, userId)`, the same user always gets
the same result across requests and restarts, and increasing the percentage only ever
**adds** users to the treatment group.

---

## Caching & invalidation

- Evaluations read through `FlagCacheService`, backed by a Caffeine cache keyed by flag
  name. On a miss it loads the flag (and its rules) from Postgres, stores an immutable
  `FlagDefinition` snapshot, and serves subsequent reads from memory.
- Every write (`create`/`update`/`delete`) **invalidates** the affected key (and re-warms
  it on create/update), so the next evaluation reflects the change immediately.
- Snapshots are immutable and decoupled from JPA, so cached values never hold open
  sessions or lazy proxies.

---

## Graceful degradation

If the database is unavailable on a cache miss:

- If a (possibly stale) snapshot is cached, it is served and the response is tagged
  `FALLBACK_STALE_CACHE`.
- Otherwise the service **fails closed** to `OFF` with `FALLBACK_DB_UNAVAILABLE`, so an
  outage never silently switches risky features on.

The datasource is configured with `initialization-fail-timeout: -1` so the app still
starts if Postgres is briefly unavailable at boot.

---

## Testing

```bash
./mvnw test
```

Unit tests (no database/Docker required) cover:

- **`EvaluationEngineTest`** — default fallback, rule precedence by priority, AND
  semantics, disabled kill-switch, case-insensitivity, rollout boundaries, rollout
  determinism, and rollout distribution (~configured percentage).
- **`RolloutHasherTest`** — bucket range, determinism, per-flag salting.
- **`FlagCacheServiceTest`** — read-through caching (DB hit once), invalidation forces
  reload, `peek`/`put` behaviour.
- **`FlagServiceTest`** — create/update/delete trigger the correct cache invalidation.
- **`EvaluationServiceTest`** — DB-unavailable fallback to stale cache and fail-closed.
- **`FeatureFlagIntegrationTest`** — full HTTP round trip (controller → service → cache →
  repository) on an in-memory database: create, evaluate (rule + default), an update that
  is visible immediately (proving cache invalidation), delete, plus `400`/`404` handling.

---

## CI

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push/PR:

1. **lint** — `./mvnw checkstyle:check`
2. **test** — `./mvnw test` (uploads Surefire reports)
3. **build** — `./mvnw clean package -DskipTests` (after lint + test pass)

---

## Project layout

```
src/main/java/com/example/featureflags
├── FeatureFlagsApplication.java
├── config/        # Caffeine cache configuration
├── controller/    # REST controllers + global exception handler
├── domain/        # Enums + immutable evaluation model (FlagDefinition, rules…)
├── dto/           # Request/response records + ApiError
├── entity/        # JPA entities
├── exception/     # Domain exceptions
├── repository/    # Spring Data JPA repository
└── service/       # FlagService, EvaluationService, EvaluationEngine, cache, hasher
src/main/resources
├── application.yml
└── db/migration/  # Flyway migrations (schema + seed)
```

Layering is strict: **controller → service → repository**, with the cache and evaluation
engine living in the service layer.
