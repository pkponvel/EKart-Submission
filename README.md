# EKart - Ecommerce Microservices Platform

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.0-brightgreen?logo=spring)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.2-blue?logo=spring)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-3.7-231F20?logo=apachekafka)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-7.0-47A248?logo=mongodb&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Tests](https://img.shields.io/badge/tests-63%20unit%20%2B%2033%20e2e-success)
![License](https://img.shields.io/badge/license-Internal-lightgrey)

A production-grade ecommerce platform built on Java 21 + Spring Boot 3, demonstrating microservices architecture, event-driven communication with Kafka, polyglot persistence (MySQL + MongoDB + Redis), and an API Gateway pattern with JWT-based authentication.

---

## Table of Contents

- [Architecture](#architecture)
- [Services](#services)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Quick Start](#quick-start)
- [Build](#build)
- [Run with Docker](#run-with-docker)
- [Run Locally (Dev Mode)](#run-locally-dev-mode)
- [API Documentation (Swagger)](#api-documentation-swagger)
- [Testing](#testing)
- [Integration Tests](#integration-tests)
- [Configuration](#configuration)
- [Troubleshooting](#troubleshooting)

---

## Architecture

```
                                ┌─────────────┐
                                │   Client    │
                                └──────┬──────┘
                                       │
                                       ▼
                             ┌──────────────────┐
                             │   API Gateway    │  :8080
                             │  (Spring Cloud   │
                             │     Gateway)     │
                             └──────┬───────────┘
                                    │  JWT validated
                ┌───────────┬───────┼──────────┬──────────┐
                ▼           ▼       ▼          ▼          ▼
        ┌─────────┐  ┌─────────┐ ┌──────┐ ┌───────┐ ┌─────────┐
        │  Auth   │  │ Product │ │ Cart │ │ Order │ │ Payment │
        │ :8081   │  │  :8082  │ │:8083 │ │ :8084 │ │  :8085  │
        └────┬────┘  └────┬────┘ └──┬───┘ └───┬───┘ └────┬────┘
             │            │         │         │          │
             │            │         │         │          │
             └────────────┴─────────┴─────────┴──────────┘
                                 │
                                 ▼ Kafka events
                          ┌──────────────┐
                          │ Notification │  :8086
                          │   Service    │
                          └──────────────┘

  Data Stores:
  ├─ MySQL          (auth, catalog, order, payment, notification)
  ├─ MongoDB        (cart)
  ├─ Redis          (cache for cart, catalog)
  ├─ Elasticsearch  (product search — currently stubbed)
  └─ Kafka          (event backbone, outbox pattern)
```

### Service Dependency Flow

```
  Auth ─────┐
            │
  Product ──┼──> Cart ──> Order ──> Payment
            │                 │
            └─────────────── Kafka ─────────────> Notification
```

- **Auth** issues JWT tokens consumed by all other services (via Gateway).
- **Cart** validates products against **Product Catalog** before adding items.
- **Order** snapshots **Cart** during checkout and consumes payment events from Kafka.
- **Payment** publishes `payment.succeeded/failed/refunded` events to Kafka.
- **Notification** subscribes to all domain events (`user.registered`, `order.created`, `payment.succeeded`, etc.) and sends emails/SMS.

### Key Design Decisions

- **Microservices**: Each domain has its own service, database, and lifecycle.
- **Database-per-Service**: Each microservice owns its own schema/database. Services never access another service's database directly. Cross-service communication occurs through REST APIs and Kafka events.
- **API Gateway**: Single entry point that validates JWT and forwards identity headers (`X-User-Id`, `X-User-Email`, `X-User-Roles`).
- **Outbox Pattern**: Every service writes domain events to an `outbox_events` table; a scheduler publishes them to Kafka reliably.
- **Polyglot Persistence**: MySQL for transactional services, MongoDB for cart (flexible schema), Redis for caching.
- **Idempotency**: Checkout and notification processing use idempotency keys to safely handle retries.
- **JWT Auth**: HS384 signed tokens, refresh-token rotation, BCrypt password hashing.

---

## Services

| Service | Port | Database | Responsibility |
|---------|------|----------|----------------|
| **API Gateway** | 8080 | – | Routing, JWT validation, CORS, header forwarding |
| **User Auth Service** | 8081 | MySQL `user_auth_db` | Registration, login, JWT, refresh tokens, addresses |
| **Product Catalog Service** | 8082 | MySQL `product_catalog_db` + Redis | Products, categories, search, admin CRUD |
| **Cart Service** | 8083 | MongoDB `cart_db` + Redis | Shopping cart management |
| **Order Service** | 8084 | MySQL `order_db` | Checkout, order lifecycle, payment event consumer |
| **Payment Service** | 8085 | MySQL `payment_db` | Payment initiation, confirmation, refunds, mock provider |
| **Notification Service** | 8086 | MySQL `notification_db` | Kafka-driven notifications (email/SMS) |

---

## Technology Stack

- **Language**: Java 21 (Amazon Corretto)
- **Framework**: Spring Boot 3.3.0, Spring Cloud 2023.0.2
- **Persistence**: Spring Data JPA (Hibernate), Spring Data MongoDB, Spring Data Redis
- **Migrations**: Flyway
- **Messaging**: Apache Kafka (KRaft mode)
- **Security**: Spring Security, JJWT 0.12.5 (HS384)
- **Build**: Maven (multi-module)
- **Containerization**: Docker, Docker Compose
- **API Docs**: SpringDoc OpenAPI 2.5.0 (Swagger UI)
- **Testing**: JUnit 5, Mockito, Spring Boot Test
- **Utilities**: Lombok, MapStruct

---

## Project Structure

```
EKart/
├── api-gateway/                    # Spring Cloud Gateway (reactive)
├── user-auth-service/              # Auth + user profile management
├── product-catalog-service/        # Products, categories, search
├── cart-service/                   # MongoDB-backed shopping cart
├── order-service/                  # Order checkout and lifecycle
├── payment-service/                # Payment processing with outbox
├── notification-service/           # Kafka-driven notifications
│
├── infra/
│   └── mysql-init/                 # MySQL database init script
│
├── integration-tests/
│   └── run-e2e.sh                  # End-to-end smoke tests
│
├── .mvn/settings.xml               # Project-local Maven settings (Maven Central)
├── docker-compose.yml              # Full stack (infra + 7 services)
├── pom.xml                         # Parent POM (multi-module)
└── README.md                       # You are here
```

Each service follows a consistent package layout:
```
src/main/java/com/ecommerce/<service>/
├── config/         # Spring configuration (security, kafka, openapi)
├── controller/     # REST controllers
├── domain/
│   ├── entity/     # JPA entities or Mongo documents
│   └── enumtype/   # Enum types
├── dto/
│   ├── request/    # Request DTOs (records)
│   └── response/   # Response DTOs (records)
├── exception/      # Custom exceptions + GlobalExceptionHandler
├── kafka/          # Kafka producers/consumers
├── repository/     # Spring Data repositories
├── scheduler/      # Scheduled tasks (e.g., OutboxPublisher)
├── security/       # JWT, filters (where applicable)
└── service/        # Business logic
```

---

## Prerequisites

| Tool | Version |
|------|---------|
| **JDK** | 21 (Amazon Corretto recommended) |
| **Maven** | 3.9+ |
| **Docker** | 24+ with Docker Compose v2 |

Optional for local development:
- IntelliJ IDEA or VS Code with Java extensions
- `curl` and `python3` for running integration tests

---

## Quick Start

```bash
mvn clean package -DskipTests -s .mvn/settings.xml

docker compose up -d

open http://localhost:8080/swagger-ui.html
```

---

## Build

The project uses a Maven multi-module build. Maven Central is used via the project-local settings file at `.mvn/settings.xml`.

```bash
# Compile everything
mvn clean compile -s .mvn/settings.xml

# Run all unit tests
mvn test -s .mvn/settings.xml

# Full build with install
mvn clean install -s .mvn/settings.xml

# Skip tests (faster)
mvn clean install -s .mvn/settings.xml -DskipTests
```

If your `JAVA_HOME` doesn't point to JDK 21:
```bash
JAVA_HOME=/path/to/jdk-21 mvn clean install -s .mvn/settings.xml
```

---

## Run with Docker

The fastest way to get everything running:

```bash
# 1. Build the JARs
mvn clean package -s .mvn/settings.xml -DskipTests

# 2. Start the full stack (infra + all 7 services)
docker compose up -d

# 3. Verify
curl http://localhost:8080/actuator/health
```

If you want to skip Elasticsearch/Kibana (slow image pulls, search is stubbed anyway):

```bash
# Start only the infra you need
docker compose up -d mysql mongodb redis kafka

# Then start application services
docker compose up -d user-auth-service product-catalog-service cart-service \
                     order-service payment-service notification-service api-gateway
```

To stop everything (data persists in volumes):
```bash
docker compose down
```

To stop and **delete** all data:
```bash
docker compose down -v
```

---

## Run Locally (Dev Mode)

If you prefer running services directly with Maven for fast iteration:

```bash
# 1. Start only the infra
docker compose up -d mysql mongodb redis kafka

# 2. Run a single service
mvn spring-boot:run -pl user-auth-service -s .mvn/settings.xml

# Or, run the packaged JAR
java -jar user-auth-service/target/user-auth-service-1.0.0-SNAPSHOT.jar
```

---

## API Documentation (Swagger)

Once services are running, Swagger UI is available for each service:

| Service | Swagger UI | API Docs JSON |
|---------|-----------|---------------|
| Auth | http://localhost:8081/swagger-ui.html | http://localhost:8081/api-docs |
| Product Catalog | http://localhost:8082/swagger-ui.html | http://localhost:8082/api-docs |
| Cart | http://localhost:8083/swagger-ui.html | http://localhost:8083/api-docs |
| Order | http://localhost:8084/swagger-ui.html | http://localhost:8084/api-docs |
| Payment | http://localhost:8085/swagger-ui.html | http://localhost:8085/api-docs |
| Notification | http://localhost:8086/swagger-ui.html | http://localhost:8086/api-docs |
| API Gateway | http://localhost:8080/swagger-ui.html | http://localhost:8080/api-docs |

Each Swagger UI includes a "Authorize" button for testing JWT-protected endpoints — paste your `accessToken` (without the `Bearer ` prefix).

---

## Testing

### Unit Tests

**63 unit tests across all services**, covering:

| Service | Tests | Coverage |
|---------|-------|----------|
| User Auth | 12 | Register, login, refresh, edge cases |
| Product Catalog | 3 | CRUD + search |
| Cart | 4 | Add / update / remove / clear |
| Order | 5 | Checkout flow, validations |
| Payment | 18 | Service + provider + controller |
| Notification | 19 | Service, renderer, sender, consumers |
| API Gateway | 9 | JWT validation, header relay filter |

Run all tests:
```bash
mvn test -s .mvn/settings.xml
```

Run tests for a single module:
```bash
mvn test -pl payment-service -am -s .mvn/settings.xml
```

---

## Integration Tests

End-to-end tests via the API Gateway exercise the full user journey:

```bash
# Make sure docker compose is up first
./integration-tests/run-e2e.sh
```

The suite covers:
1. **Authentication** — register, duplicate rejection, login, refresh, profile
2. **Product Catalog** — public product/category browsing
3. **Cart** — get cart, add/remove items, snapshot
4. **Orders** — checkout, listing, detail
5. **Payments** — initiate → confirm → refund + failure path
6. **Notifications** — service health
7. **Gateway Security** — 401 for unauthenticated, public paths open

Expected output: **33/33 passing**.

---

## Configuration

All services support standard Spring Boot externalized configuration. Common overrides via environment variables:

| Variable | Default | Description |
|----------|---------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/<db>` | MySQL connection |
| `SPRING_DATASOURCE_USERNAME` | `root` | MySQL user |
| `SPRING_DATASOURCE_PASSWORD` | `root` | MySQL password |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `SPRING_DATA_MONGODB_URI` | `mongodb://localhost:27017/cart_db` | Mongo (cart only) |
| `SPRING_DATA_REDIS_HOST` | `localhost` | Redis host |

Gateway-specific:
| Variable | Default |
|----------|---------|
| `AUTH_SERVICE_URI` | `http://localhost:8081` |
| `PRODUCT_CATALOG_SERVICE_URI` | `http://localhost:8082` |
| `CART_SERVICE_URI` | `http://localhost:8083` |
| `ORDER_SERVICE_URI` | `http://localhost:8084` |
| `PAYMENT_SERVICE_URI` | `http://localhost:8085` |

---

## Troubleshooting

**Build fails with Lombok errors on Java 25+**
> Use JDK 21. Lombok doesn't yet support Java 25. Set `JAVA_HOME` to JDK 21 explicitly.

**`mvn` can't download dependencies (corporate proxy)**
> The project includes `.mvn/settings.xml` that uses Maven Central. Always pass `-s .mvn/settings.xml` when building.

**Docker build fails: "package does not exist"**
> Run `mvn clean package -DskipTests` first to build JARs locally — Dockerfiles copy pre-built artifacts.

**Service fails with "wrong column type" on startup**
> Schema mismatch between Flyway-managed schema and JPA `ddl-auto`. The project uses `ddl-auto: none` — Flyway owns the schema.

**Product Catalog health is DOWN (503)**
> The health indicator checks Elasticsearch. ES is defined in `docker-compose.yml` but if you started services without it (e.g., `docker compose up -d mysql mongodb redis kafka ...`), the health check will report DOWN. Either start ES (`docker compose up -d elasticsearch`) or ignore — all non-search APIs work fine since `SearchService` is currently a stub.

**Cart returns 404 "Product not found" when adding items**
> Cart validates products against the catalog. Seed products via `POST /api/v1/admin/products` (admin role required) before adding to cart.

---

## License

Internal educational project. Not for production use as-is.
