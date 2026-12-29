# Plume — Event-Driven Ride-Hailing Backend

Plume is a ride-hailing backend built with Java and Spring Boot, exploring microservices architecture, event-driven communication, and distributed systems concepts.

The project models the core ride-request workflow: a rider requests a trip, the system identifies a suitable nearby driver, and the trip progresses through its lifecycle.

Rather than building this as a single monolithic application, Plume is being developed as a collection of independently deployable services that communicate asynchronously through Apache Kafka.

> **Project status:** In active development. Trip management, the transactional outbox with its publishing relay, and event consumption in the Matching Service are implemented. Driver matching and the broader ride-hailing workflow are being developed incrementally.

---

## Architecture

Plume currently consists of two services:

- **Trip Service:** Responsible for trip management: creating, retrieving, listing and cancelling trips, and publishing trip events through a transactional outbox.
- **Matching Service:** Consumes trip events and serves as the foundation for driver discovery and assignment.

Services communicate through Kafka rather than making synchronous HTTP calls to one another.

### High-level architecture

```mermaid
flowchart TD
    Rider["Rider / Client"]

    subgraph Services["Application Services"]
        TS["Trip Service"]
        MS["Matching Service"]
    end

    subgraph Infrastructure["Infrastructure"]
        DB[("PostgreSQL")]
        OB[("Outbox Table")]
        K["Apache Kafka"]
    end

    Rider -->|"HTTP Request"| TS
    TS -->|"Persist trip"| DB
    TS -->|"Persist event in same transaction"| OB
    OB -->|"Scheduled outbox publisher"| K
    K -->|"trip-events"| MS
```

---

## Engineering Highlights

### 1. Microservices Architecture

The application separates responsibilities into independently deployable Spring Boot services.

- **Service boundaries:** Trip management and driver matching are separated into distinct services.
- **Independent persistence:** The Trip Service owns its trip data, while other services consume events rather than directly accessing its database.
- **Asynchronous communication:** Apache Kafka provides the communication layer between services, reducing direct runtime dependencies.

### 2. Event-Driven Communication with Apache Kafka

Kafka is used to facilitate asynchronous communication between services.

- All trip events are published to a single `trip-events` topic, keyed by trip ID so that each trip's events are consumed in order.
- Every event carries an envelope (`eventId`, `eventType`, `occurredAt`) alongside its domain fields.
- The Matching Service deserializes events polymorphically based on `eventType`, using a sealed `TripEvent` hierarchy. Unrecognised event types fall back to an `UnknownTripEvent` instead of breaking the consumer.
- Kafka type headers are disabled, so services share an event contract (field names and `eventType` values) rather than Java class names.
- Kafka consumer groups support independent event consumption and offset management.

Two events are currently published:

- `TRIP_REQUESTED`: a new trip has been created.
- `TRIP_CANCELLED`: a trip has been cancelled.

The Matching Service currently logs both. Messages it cannot deserialize are logged and skipped, so they don't block the events behind them.

### 3. Transactional Outbox Pattern

To address the dual-write problem associated with persisting application data and publishing events, Plume uses the transactional outbox pattern.

When a trip is created or cancelled, the trip record and its corresponding event are persisted within the same database transaction.

This ensures that either both records are committed or neither is, preventing inconsistencies where a trip change is successfully persisted but its corresponding event is lost.

A scheduled **outbox publisher** then relays these events to Kafka:

- It picks up unpublished events in creation order, one at a time.
- It waits for Kafka to acknowledge each event before marking it as published.
- If publishing fails, it stops and retries on the next run, preserving order.

This gives **at-least-once** delivery: an event may occasionally be delivered more than once (for example, if the service stops between sending and marking it as published), so consumers should deduplicate using `eventId`.

### 4. Trip Lifecycle State Machine

Trip status changes are enforced by an explicit state machine:

```mermaid
stateDiagram-v2
    [*] --> REQUESTED
    REQUESTED --> ASSIGNED
    REQUESTED --> CANCELLED
    REQUESTED --> NO_DRIVERS_AVAILABLE
    ASSIGNED --> IN_PROGRESS
    ASSIGNED --> CANCELLED
    IN_PROGRESS --> COMPLETED
```

Each transition also records when it happened (for example `assignedAt` or `cancelledAt`). Invalid transitions are rejected with `409 Conflict`. Trips also use optimistic locking, so concurrent updates to the same trip cannot silently overwrite each other.

### 5. Containerized Infrastructure

Docker Compose is used to manage the local development infrastructure, including PostgreSQL, Apache Kafka, and Redis.

This provides a reproducible environment for developing and testing the services without requiring separate manual installations of these dependencies.

---

## Technology Stack

| Category | Technologies |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4 |
| Database | PostgreSQL |
| Messaging | Apache Kafka |
| Caching | Redis (infrastructure provisioned; integration pending) |
| Containerization | Docker, Docker Compose |
| Build Tool | Maven |
| Testing | JUnit 5 |

---

## Project Structure

```text
plume/
├── trip-service/
│   └── src/
│       ├── main/
│       └── test/
│
├── matching-service/
│   └── src/
│       ├── main/
│       └── test/
│
├── compose.yaml
├── .env.example
└── README.md
```

Each service is maintained as an independent Spring Boot application with its own dependencies, configuration, and tests.

---

## Getting Started

### Prerequisites

- Java (version compatible with the service build configuration)
- Docker Engine
- Docker Compose
- Git

### 1. Clone the repository

```bash
git clone https://github.com/ktnbuilds/plume.git
cd plume
```

### 2. Configure environment variables

Docker Compose reads `POSTGRES_PASSWORD` from a `.env` file in the repository root. Create it from the example and set your own password:

```bash
cp .env.example .env
```

The Trip Service uses environment variables for its database connection:

```env
DB_URL=jdbc:postgresql://localhost:5433/trip_db
DB_USER=trip_user
DB_PASSWORD=your_database_password
```

Configure these in your local environment before starting the service. `DB_PASSWORD` must match `POSTGRES_PASSWORD`.

### 3. Start the infrastructure

```bash
docker compose up -d
```

This starts the infrastructure services defined in `compose.yaml`.

### 4. Run the application services

Start each Spring Boot service independently from its respective directory.

For example:

```bash
cd trip-service
./mvnw spring-boot:run
```

In another terminal:

```bash
cd matching-service
./mvnw spring-boot:run
```

### 5. Try it out

Create a trip:

```bash
curl -X POST http://localhost:8081/api/trips \
  -H "Content-Type: application/json" \
  -d '{
        "riderId": "3f1c2a4e-8b7d-4c6a-9e2f-1a2b3c4d5e6f",
        "pickupLocation":  { "latitude": 6.5244, "longitude": 3.3792 },
        "dropoffLocation": { "latitude": 6.4550, "longitude": 3.3941 }
      }'
```

Within about a second, the outbox publisher sends a `TRIP_REQUESTED` event to Kafka and the Matching Service logs it.

### Trip Service API

All endpoints are served under `/api` on port `8081`, and every response is wrapped in a consistent `ApiResponse` envelope.

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/trips` | Request a new trip |
| `GET` | `/api/trips/{tripId}` | Get a trip by ID |
| `GET` | `/api/trips` | List trips (paged; max page size 50; sortable by `requestedAt`) |
| `PATCH` | `/api/trips/{tripId}/cancel` | Cancel a trip |

---

## Development Roadmap

Plume is being developed incrementally, with the following areas forming the broader development roadmap:

- [x] Initial Trip Service implementation with PostgreSQL persistence.
- [x] Initial Matching Service setup.
- [x] Kafka producer and consumer integration.
- [x] Trip-request event serialization and deserialization.
- [x] Transactional outbox table and atomic event persistence.
- [x] Outbox event publishing relay with ordered, at-least-once delivery.
- [x] Polymorphic event consumption with a single `trip-events` topic.
- [ ] Consumer idempotency, dead-letter handling, and broader failure handling.
- [ ] Driver Service for driver registration, profiles, availability, and location updates.
- [ ] Nearby driver discovery and trip assignment.
- [ ] Driver reservation and concurrency handling.
- [ ] Redis integration for geospatial driver discovery and availability.
- [ ] Authentication and authorization.
- [ ] Notification service and broader trip lifecycle management.
- [ ] Comprehensive integration and end-to-end testing.

---

## Motivation

Plume is a personal backend engineering project focused on understanding the challenges that arise when moving beyond a traditional monolithic application.

Through its development, I'm exploring distributed systems concepts such as asynchronous communication, data consistency across service boundaries, event delivery guarantees, concurrency, and service ownership.

The goal is to build a working ride-hailing backend while developing a deeper understanding of the engineering decisions involved in designing and implementing distributed applications.
