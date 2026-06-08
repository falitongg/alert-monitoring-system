# NSS — Server Room Monitoring System

Microservice system that monitors simulated physical conditions in a server room (temperature,
humidity, server reachability/ping). It ingests sensor readings over REST, evaluates them
against configured limits, raises alerts on threshold breaches, and notifies the admin.

**Course:** *Návrh softwarových systémů (NSS)*, ČVUT. <br>
**Team:** Krisztina Lengyel, Aisulu Akhmetova, Anton Sokolov, Kirill Cheboratorov.

---

## Architecture

Microservices behind a single API Gateway. Synchronous traffic enters through the Gateway
(REST); services communicate with each other asynchronously over Kafka (event-driven SAGA,
no central orchestrator).

```
client / sensor sim ──REST──► API Gateway (Basic Auth + request logging)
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
| API Gateway          | 8080 | single entry point, Basic Auth, request logging, routing |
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
Elasticsearch support is implemented in Sensor Service, but Elasticsearch is not currently included in the local Docker Compose stack.
Nginx is not part of the running stack yet.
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
| Nginx load balancer / Dockerfiles           | TODO   | services currently run on host; compose provides infra only     |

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
./full_system_test.sh          # override with GW=... KAFKA_CTR=... if needed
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

## Build
```bash
mvn clean install      # whole reactor
```
Modules: `common`, `api-gateway`, `ingestion-service`, `sensor-service`, `alert-service`,
`notification-service`.

## Versioning
Source is versioned in GitLab; commits follow Conventional Commits
(`feat(scope): ...`, `fix(...)`, `test(...)`, `chore(...)`).