# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository layout

Plume is an event-driven ride-hailing backend. The git repo root holds several **independent** Spring Boot services (no parent POM / multi-module build). Each has its own `pom.xml`, Maven wrapper, and `application.yaml`, so run Maven commands from inside a service directory:

- `trip-service/`: REST API for trips, PostgreSQL persistence, transactional outbox + scheduled outbox publisher. Port `8081`, context path `/api` (e.g. `POST /api/trips`).
- `matching-service/`: Kafka consumer of the `trip-events` topic; foundation for driver matching. No database yet.
- `compose.yaml`: local infra: Postgres 18 (host port **5433**, db `trip_db`, user `trip_user`), Kafka 4.x (`localhost:9092`), Redis 8 (provisioned, not yet used by any service).
- `.env.example`: template for the root `.env` (`POSTGRES_PASSWORD`) read by Docker Compose.

Stack: Java 21, Spring Boot 4.x, Lombok, **Jackson 3** (databind packages are `tools.jackson.*`; annotations such as `@JsonTypeInfo` / `@JsonIgnoreProperties` still live in `com.fasterxml.jackson.annotation`).

## Commands

```bash
# Infra (repo root; needs POSTGRES_PASSWORD, read from the root .env — copy .env.example)
docker compose up -d

# Per service (cd trip-service or matching-service)
./mvnw spring-boot:run
./mvnw clean package          # build + tests
./mvnw test                   # all tests
./mvnw test -Dtest=ClassName            # single test class
./mvnw test -Dtest=ClassName#method     # single test method
```

trip-service needs `DB_URL`, `DB_USER`, `DB_PASSWORD` set in the environment (e.g. `DB_URL=jdbc:postgresql://localhost:5433/trip_db`, `DB_USER=trip_user`). The existing `@SpringBootTest` context-load tests need the infra running. Schema is managed by Hibernate `ddl-auto: update` (no Flyway/Liquibase). It does not update the check constraints Hibernate generates for enum columns, so after adding an `EventType` or `TripStatus` value, existing databases must drop the old constraint by hand (e.g. `outbox_events_event_type_check`) or inserts fail.

## Architecture

### Services communicate only through Kafka
No service calls another over HTTP or reads another's database. Each consumer keeps **its own copy** of event classes (e.g. `TripRequested` and `Location` exist in both `trip` and `matching` packages). Changing an event's shape means updating both sides by hand.

All trip events go to a single topic, `trip-events` (constant `TripEventProducer.TOPIC`, declared as a `NewTopic` bean in `KafkaConfig`), keyed by trip id so a trip's events stay ordered. The matching listener hardcodes the same topic string.

Type headers are disabled on both sides. Dispatch is by the `eventType` field in the payload instead:
- trip-service: domain events are records implementing the sealed interface `trip/event/TripEvent` (`tripId()`, `occurredAt()`, `eventType()`). The `EventType` enum (`TRIP_REQUESTED`, `TRIP_CANCELLED`) is stored on each outbox row.
- matching-service: `spring.json.value.default.type` is the sealed interface `TripEvent`, which uses `@JsonTypeInfo(property = "eventType")` + `@JsonSubTypes` to pick the record. Unknown types fall back to `UnknownTripEvent` instead of failing. A new event type needs a new `EventType` value and `TripEvent` record (and `permits` clause) in trip-service, and a new record + `@JsonSubTypes` entry (and `permits` clause) in matching-service, plus a case in `TripEventListener`'s exhaustive `switch`.

The matching consumer wraps `JacksonJsonDeserializer` in `ErrorHandlingDeserializer`, so messages that cannot be deserialized are logged and skipped (no dead-letter topic yet).

### Transactional outbox (trip-service)
`TripService.createTrip` and `cancelTrip` save the `Trip` and an `OutboxEvent` (`tripId`, `eventType`, JSON `payload` as `ObjectNode`, `createdAt`, nullable `publishedAt`) in **one transaction**. Domain code must not publish to Kafka directly; new events should be written to the outbox the same way, through `TripService.saveToOutbox(TripEvent)`. The domain event record (e.g. `trip/event/TripRequested`) holds the domain fields and `occurredAt`, taken from the matching timestamp on the trip.

`OutboxPublisher` is the relay: a `@Scheduled` job (`outbox.publisher.fixed-delay`, default 1000 ms) that repeatedly takes the oldest unpublished row (`findFirstByPublishedAtIsNullOrderByCreatedAtAscIdAsc`), enriches a copy of the payload with envelope fields `eventId` (outbox row id) and `eventType`, sends it via `TripEventProducer` and waits for the ack (10 s timeout), then calls `OutboxEventService.markAsPublished(id)` in its own transaction. On any failure it stops the batch and retries on the next tick, so delivery is **at-least-once** and in order; consumers should dedupe by `eventId`. Scheduling is switched off with `outbox.publisher.enabled=false` (`SchedulingConfig`).

`idx_outbox_published_at` indexes `outbox_events` (a TODO in `OutboxEvent` is to make it a partial index on unpublished rows).

### Trip state machine
`TripStatus.allowedNext()` defines legal transitions (`REQUESTED → ASSIGNED | CANCELLED | NO_DRIVERS_AVAILABLE`, `ASSIGNED → IN_PROGRESS | CANCELLED`, `IN_PROGRESS → COMPLETED`). Mutate status only through `Trip.assign(driverId)`, `start()`, `complete()`, `cancel()` and `expireSearch()` (→ `NO_DRIVERS_AVAILABLE`). Each also sets its timestamp (`assignedAt`, `startedAt`, `completedAt`, `cancelledAt`, `searchExpiredAt`); there is no generic status setter. Illegal moves throw `InvalidTripStatusTransitionException` (mapped to 409). `Trip` has `@Version` optimistic locking (conflicts also map to 409).

### REST conventions (trip-service)
- Endpoints: `POST /trips`, `GET /trips/{id}`, `GET /trips` (paged), `PATCH /trips/{id}/cancel`.
- Every response is wrapped in `ApiResponse<T>` (`ApiResponse.success(...)` / `failure(...)`); errors are mapped centrally in `exception/GlobalExceptionHandler`.
- Request/response DTOs are records; responses are built with `TripResponseDto.from(entity)`.
- Paged endpoints return `PagedModel`, cap page size at 50, and whitelist sort fields with `SortValidator.validate(pageable, allowedFields)`.
- Entities use protected no-arg constructors, `@PrePersist`/`@PreUpdate` timestamps, and UUID ids.

## Commit style

Conventional commits scoped by service, e.g. `feat(matching-service): ...`, `build(trip-service): ...`, `chore(trip-service): ...`, `docs: ...`.
