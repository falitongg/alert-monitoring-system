# NSS — Server Room Monitoring System

Microservice system that monitors simulated physical conditions in a server room (temperature,
humidity, server reachability/ping). It ingests sensor readings over REST, evaluates them
against configured limits, raises alerts on threshold breaches, and notifies the admin.

**Course:** *Návrh softwarových systémů (NSS)*, ČVUT. <br>
**Team:** Krisztina Lengyel, Aisulu Akhmetova, Anton Sokolov, Kirill Cheboratorov.

---

## Architecture

Microservices behind an API Gateway. Synchronous traffic enters over REST; in the Docker stack
an Nginx reverse proxy (port 80) is the public entry point and load-balances across the API
Gateway instances, which handle Basic Auth, request logging and routing. Services communicate
with each other asynchronously over Kafka (event-driven SAGA, no central orchestrator).

```
client / sensor sim ──REST──► Nginx LB (:80, round-robin across gateways)
                                   │
                                   ▼
                              API Gateway (Basic Auth + request logging)
                                   │ routes by path prefix
        ┌──────────────────────────┼───────────────────────────┐
        ▼                          ▼                            ▼
  Ingestion Service          Sensor Service               Alert Service
  POST /api/ingest/data      /api/sensors, /api/areas,    /api/alerts
        │                    /api/limits                        ▲
        │ produce                  │ produce limit-changes      │ consume sensor-data
        └──► Kafka [sensor-data] ◄─┘                            │ consume limit-changes
                   │                                            │ produce alerts
                   └────────────────────────────────────────────┘
                                                                 │
                                                          Kafka [alerts]
                                                                 ▼
                                                       Notification Service
                                                       (consumes alerts,
                                                        delivers + audit log)
```

### Service ports

| Service              | Port | Role                                                    |
|----------------------|------|---------------------------------------------------------|
| API Gateway          | 8080 | Basic Auth, request logging, routing (entry point is Nginx :80 in Docker) |
| Sensor Service       | 8081 | sensors/areas/limits CRUD, current value, history        |
| Ingestion Service    | 8082 | accepts readings, validates, publishes to `sensor-data`  |
| Alert Service        | 8083 | evaluates readings vs limits, creates alerts             |
| Notification Service | 8084 | consumes alerts, delivers notification, writes audit log |

### Kafka topics

| Topic           | Producer          | Consumer(s)                     | Payload            |
|-----------------|-------------------|---------------------------------|--------------------|
| `sensor-data`   | Ingestion         | Alert Service, Sensor Service   | SensorReading      |
| `limit-changes` | Sensor Service    | Alert Service                   | LimitChangedEvent  |
| `alerts`        | Alert Service     | Notification Service            | AlertCreatedEvent  |

---

## Tech stack

- **Java 17**, **Spring Boot 4.0.6** (Spring Framework 7), Maven multi-module reactor.
- **PostgreSQL 16** — one database per stateful service (sensor / alert / notification).
- **Apache Kafka 4.x** — asynchronous inter-service messaging.
- **Spring Security** — Basic Auth enforced at the Gateway (roles `ADMIN`, `USER`).
- **Lombok**, **Jackson 3** (`tools.jackson`).

> **Divergence from the analysis document.** 
The design specifies Hazelcast (current value cache), Elasticsearch (history/search) and an Nginx load balancer.
Hazelcast is implemented in Sensor Service and is used for caching current sensor values and calculating area averages.
Elasticsearch is implemented in Sensor Service and is used for storing historical sensor readings and searching by sensor type, area and time range.
Alert limits are still kept in Alert Service's PostgreSQL table `alert_limit_snapshots`.
Elasticsearch and Nginx are now part of the Docker Compose stack (see [Running the full stack in Docker](#running-the-full-stack-in-docker)).
The Notification Service `EMAIL` strategy is a stdout stub (no real SMTP).

---

## Implemented status (what is done & where)

| Capability                                  | Status | Location                                                        |
|---------------------------------------------|--------|-----------------------------------------------------------------|
| API Gateway routing + Basic Auth            | done   | `api-gateway` (`RouteResolver`, `SecurityConfig`)               |
| Request logging interceptor                 | done   | `api-gateway/.../interceptor/RequestLoggingInterceptor.java`    |
| Reading ingestion + validation              | done   | `ingestion-service` (`IngestionController`, `ValidatedSensorReadingDecorator`) |
| Sensor / Area / Limit CRUD                  | done   | `sensor-service/.../controller/*`                               |
| Limit propagation to Alert Service          | done   | `sensor-service/.../kafka/LimitProducer` → `alert-service/.../kafka/LimitConsumer` |
| Alert evaluation + persistence              | done   | `alert-service/.../service/AlertService`                        |
| Alert fan-out (Observer)                    | done   | `alert-service/.../observer/*`                                  |
| Notification delivery + audit log           | done   | `notification-service/.../service/NotificationService`          |
| Relational DB                               | done   | PostgreSQL per service                                           |
| Kafka messaging                             | done   | 3 topics (see above)                                            |
| Hazelcast cache                             | done   |`sensor-service/.../service/SensorReadingService` (current sensor values cache + area averages)                     |
| Elasticsearch search                        | done   | `sensor-service/.../controller/SensorController` (sensor history indexing and multi-criteria search              |
| Nginx load balancer / Dockerfiles           | done   | `nginx` reverse proxy + Dockerfile per service; full stack via Docker Compose (see [Running the full stack in Docker](#running-the-full-stack-in-docker)) |

### Design patterns (≥5 required)

| Pattern        | Where                                                                 |
|----------------|-----------------------------------------------------------------------|
| Decorator      | `ingestion-service` `ValidatedSensorReadingDecorator`                 |
| Factory Method | `sensor-service` `SensorReadingFactory`                               |
| Builder        | `sensor-service` `SensorQueryBuilder`                                 |
| Observer       | `alert-service` `SensorEventPublisher` + `AlertObserver` impls        |
| Strategy       | `notification-service` `NotificationStrategy` (`Email`/`Log`)         |
| Repository/DTO | all stateful services (Spring Data repositories + response records)   |

---

## Local setup

### Prerequisites
- Docker Desktop (running), JDK 17, Maven (or the IDE's bundled Maven).

> For a containerized full-stack deployment, see [Running the full stack in Docker](#running-the-full-stack-in-docker).

### 1. Start infrastructure (Kafka + databases)
```bash
docker compose up -d kafka sensor-db alert-db notification-db
```
This starts: `nss-kafka` (host port **19092**, in-network **9092**), `nss-sensor-db` (5433),
`nss-alert-db` (5434), `nss-notification-db` (5435).

### 2. Run the five services on the host (IDE or Maven)
Each service is a normal Spring Boot app. Start: api-gateway, sensor-service,
ingestion-service, alert-service, notification-service.

> ### ⚠️ Critical local-run notes
> 1. **Kafka address.** Host-run services must talk to the broker's *external* listener.
>    Set on **every** service:
>    ```
>    KAFKA_BOOTSTRAP_SERVERS=localhost:19092
>    ```
>    (In IntelliJ: *Edit Configurations → Environment variables*.) Without it the default
>    `localhost:9092` resolves to the in-network advertised host `kafka:9092`, which is
>    unreachable from the host — the consumer silently never connects.
> 2. **`@EnableKafka`.** Every service that consumes (`sensor-service`, `alert-service`,
>    `notification-service`) must have `@EnableKafka` on its `*Application` class, otherwise
>    `@KafkaListener` beans are not registered and no Kafka lines appear in the startup log.
> 3. **Notification delivery is stdout.** The `EMAIL` strategy prints to the console, it does
>    not send mail. The persistent audit is the `notification_logs` table.

### Credentials (Basic Auth at the Gateway)
- `admin` / `admin` — role `ADMIN` (full access)
- `user`  / `user`  — role `USER` (read sensors/alerts, ingest data; no writes)

RBAC: `POST/PUT/PATCH/DELETE` on `/api/sensors`, `/api/areas`, `/api/limits`, `/api/alerts`
require `ADMIN`; `GET /api/sensors/**` and `/api/alerts/**` allow `ADMIN`+`USER`;
`/api/ingest/**` requires any authenticated user.

### Database access
```bash
docker exec nss-notification-db psql -U notification_user -d notification_db \
  -c "SELECT id, alert_id, recipient, channel, status, timestamp FROM notification_logs ORDER BY id DESC;"
docker exec nss-alert-db psql -U alert_user -d alert_db \
  -c "SELECT * FROM alerts; SELECT * FROM alert_limit_snapshots;"
```

---

## Testing

### Elasticsearch search examples

```bash
curl -u user:user \
"http://localhost:8080/api/sensors/history/search?type=TEMPERATURE"

curl -u user:user \
"http://localhost:8080/api/sensors/history/search?area=ServerRoom"

curl -u user:user \
"http://localhost:8080/api/sensors/history/search?type=PING&area=ServerRoom"

curl -u user:user \
"http://localhost:8080/api/sensors/history/search?type=TEMPERATURE&from=2026-06-01T00:00:00Z&to=2026-06-08T00:00:00Z"
```

### Hazelcast examples

```bash
curl -u user:user \
"http://localhost:8080/api/sensors/areas/averages"
```

### Automated scripts (Git Bash or WSL — not PowerShell)
- `notification-service/src/test/resources/full_system_test.sh` — full black-box harness:
  auth/RBAC, REST CRUD, ingestion validation, end-to-end SAGA, direct Kafka I/O, read-side,
  negative cases, with PASS/FAIL counters.
- `notification-service/src/test/resources/test.sh` — narrow smoke test for the
  ingestion → Kafka → sensor-service pipeline.

```bash
chmod +x full_system_test.sh
./full_system_test.sh # override with GW=... KAFKA_CTR=... if needed
```

### Manual happy path (curl through the Gateway)
```bash
# 1. create a TEMPERATURE limit (threshold 30)
curl -s -u admin:admin -H 'Content-Type: application/json' \
  -d '{"name":"temp","type":"TEMPERATURE","threshold":30}' http://localhost:8080/api/limits
# 2. create an active sensor
curl -s -u admin:admin -H 'Content-Type: application/json' \
  -d '{"externalId":"A3","name":"Rack A","type":"TEMPERATURE","active":true}' http://localhost:8080/api/sensors
# 3. attach the limit to the sensor (publishes limit-changes -> alert snapshot)
curl -s -u admin:admin -X PATCH http://localhost:8080/api/sensors/A3/alert-limit/1
# 4. ingest a reading ABOVE the limit -> alert + notification
curl -s -u admin:admin -H 'Content-Type: application/json' \
  -d '{"sensorId":"A3","type":"TEMPERATURE","value":80}' http://localhost:8080/api/ingest/data
# 5. verify
curl -s -u admin:admin http://localhost:8080/api/alerts/active
```
Then confirm the line `[EMAIL -> ...] ... A3 ... 80.0 > 30.0` in the **notification-service
console** and the matching `SENT` row in `notification_logs`.

### Direct Kafka checks (inside the broker container, port 9092)
```bash
# observe a topic
docker exec nss-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic alerts --from-beginning --timeout-ms 5000
# isolate the Notification Service (produce an alert directly)
echo '{"alertId":1,"sensorId":"A3","type":"TEMPERATURE","value":99,"threshold":30,"createdAt":"2026-06-02T19:00:00Z"}' \
  | docker exec -i nss-kafka /opt/kafka/bin/kafka-console-producer.sh \
    --bootstrap-server localhost:9092 --topic alerts
```

### Troubleshooting checklist
- No `[EMAIL -> ...]` in notification console → check startup log for `partitions assigned`;
  if missing, `@EnableKafka` is absent or `KAFKA_BOOTSTRAP_SERVERS` is not `localhost:19092`.
- PowerShell errors on multi-line commands → use Git Bash/WSL, or put the command on one line.

---

## Running the full stack in Docker

### Prerequisites
- Docker Desktop (running). Building happens inside containers; JDK/Maven are not required on the host.

### 1. Build and start all services
```bash
docker compose up -d --scale api-gateway=2
```

**Why scale `api-gateway` to 2?**
The API Gateway is a stateless request router. Scaling it to 2 instances provides load distribution
and redundancy. Nginx (running on host port **80**) acts as the entry point and load-balances
across both gateway instances (internal port 8080) using a simple round-robin upstream.

**Note:** In `docker-compose.yml`, `api-gateway` has **no explicit host port mapping** — it is
only reachable via the Nginx reverse proxy on `localhost:80`. Direct calls to port `8080` will
fail.

### 2. Container status and ports

| Container               | Port     | Role                                                 |
|-------------------------|----------|------------------------------------------------------|
| **nss-nginx**           | **80**   | **Reverse proxy / load balancer (entry point)**      |
| nss-api-gateway (×2)    | *8080*   | Routes to ingestion/sensor/alert (internal, behind nginx) |
| nss-ingestion-service   | 8082     | Accepts sensor readings, publishes to Kafka          |
| nss-sensor-service      | 8081     | Sensor/area/limit CRUD, history search, caching      |
| nss-alert-service       | 8083     | Alert evaluation, persistence                        |
| nss-notification-service| 8084     | Alert consumption, notification delivery, audit log  |
| nss-kafka               | 9092     | Async messaging (internal, port 19092 for host)      |
| nss-elasticsearch       | 9200     | Historical sensor data indexing and search           |
| nss-hazelcast           | 5701     | Distributed cache for current sensor values          |
| nss-sensor-db           | 5433     | PostgreSQL (sensor data)                             |
| nss-alert-db            | 5434     | PostgreSQL (alerts)                                  |
| nss-notification-db     | 5435     | PostgreSQL (notifications)                           |

### 3. Verify the stack

#### Nginx routing (entry point on port 80)
```bash
curl -u user:user http://localhost/api/sensors
```

#### Elasticsearch (health + indices)
```bash
curl http://localhost:9200/_cluster/health
curl "http://localhost:9200/_cat/indices?v"
```

#### Hazelcast (health check)
```bash
curl http://localhost:5701/hazelcast/health
```

#### Full test suite
```bash
chmod +x test.sh
./test.sh
```

### 4. Teardown
```bash
docker compose down # stop and remove containers
docker compose down -v # also delete data volumes
```

---

## Build
```bash
mvn clean install # whole reactor
```
Modules: `common`, `api-gateway`, `ingestion-service`, `sensor-service`, `alert-service`,
`notification-service`.

## Versioning
Source is versioned in GitLab; commits follow Conventional Commits
(`feat(scope): ...`, `fix(...)`, `test(...)`, `chore(...)`).