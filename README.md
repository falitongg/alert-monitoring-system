# Monitorování serverovny
 - 3 typy senzorů — teplota, vlhkost, ping

 - bash skript každou sekundu posílá náhodná data
pokud hodnota překročí limit → vytvoří se alert, zaloguje se, odešle email

 - admin přes Postman: přidat/odebrat senzor, nastavit limit
 - user přes Postman: zobrazit aktivní alerty a data senzorů

 - Architektura:
request → Nginx (:80, round-robin) → API Gateway (2 instance, Basic Auth) → Mikroslužby (popripade komunikace pomoci Kafka)

 - 4 mikrosluzby

## Normal data flow:
```text
1. Bash skript
   └─► POST /api/ingest/data {"sensorId":"A3", "type":"temp", "value": 22.5}

2. API Gateway (:8080)
   └─► vidí /api/ingest/** → přeposílá do Ingestion Service

3. Ingestion Service (:8082)
   ├─ ValidatedSensorReadingDecorator ověří, že value není null a typ je platný
   └─► SensorProducer pošle SensorReading do Kafka topiku [sensor-data]

4. Alert Service (:8083)
   ├─ SensorConsumer čte z Kafka [sensor-data]
   ├─ AlertService porovná 22.5 < limit 75.0 → vše v pořádku
   └─ nic se nestane ✅

5. Sensor Service (:8081)
   ├─ SensorReadingConsumer čte z Kafka [sensor-data]  ← (nová třída)
   ├─► Hazelcast Map: sensorId="A3" → 22.5°C  (cachování aktuální hodnoty)
   └─► Elasticsearch: ukládá pro historii
```
## Alert data flow
```text
3. Ingestion Service
   └─► Kafka [sensor-data]: {"sensorId":"A3", "value": 81.0}

4. Alert Service
   ├─ SensorConsumer přečte zprávu
   ├─ AlertService: 81.0 > limit 75.0 → ALERT!
   ├─ uloží Alert do PostgreSQL
   ├─ SensorEventPublisher upozorní posluchače (Observer)
   └─► AlertProducer pošle Alert do Kafka topiku [alerts]

5. Notification Service (:8084)
   ├─ AlertConsumer čte z Kafka [alerts]
   ├─ NotificationStrategy vybere kanál (Strategy)
   ├─ EmailNotificationStrategy → zaloguje "would send email to admin"
   └─► uloží NotificationLog do PostgreSQL
```
Dotazy na aktualni a historicka data:
```text
Browser → GET /api/sensors/A3/current → API Gateway → Sensor Service
        → Hazelcast Map → vrátí 22.5°C  (okamžitě, bez přístupu do DB)

Browser → GET /api/sensors/A3/history?from=...
        → API Gateway → Sensor Service
        → SensorQueryBuilder sestaví ES dotaz
        → Elasticsearch → vrátí historii naměřených hodnot

```
## Project structure
```text
nss-project/
├── docker-compose.yml          ← spouští všechny mikroslužby, Kafka, PostgreSQL, 
│                                  Elasticsearch a Hazelcast najednou
├── simulator.sh                ← bash skript, každou sekundu posílá náhodná data
│                                  senzorů přes POST na API Gateway
│
├── api-gateway/
│   ├── pom.xml                 ← Maven závislosti pro Spring Cloud Gateway
│   └── src/main/
│       ├── java/com/iotmonitor/gateway/
│       │   ├── GatewayApplication.java
│       │   │                   ← spouští API Gateway (main metoda)
│       │   └── interceptor/
│       │       └── RequestLoggingInterceptor.java
│       │                       ← zachytí každý příchozí HTTP požadavek
│       │                          a zaloguje ho (metoda, URL, čas)
│       └── resources/
│           └── application.yml ← definuje routovací pravidla (která URL
│                                  jde na kterou mikroslužbu) + Basic Auth
│
├── ingestion-service/
│   ├── pom.xml                 ← Maven závislosti (Kafka, Spring Web)
│   └── src/main/java/com/iotmonitor/ingestion/
│       ├── IngestionApplication.java
│       │                       ← spouští Ingestion Service (main metoda)
│       ├── controller/
│       │   └── IngestionController.java
│       │                       ← přijímá POST /api/ingest/data s měřením
│       │                          ze senzoru (JSON body)
│       ├── model/
│       │   └── SensorReading.java
│       │                       ← datová třída: sensorId, type, value, timestamp
│       ├── validation/
│       │   └── ValidatedSensorReadingDecorator.java
│       │                       ← obalí SensorReading a zkontroluje, že
│       │                          value není null a typ je platný (Decorator)
│       └── kafka/
│           └── SensorProducer.java
│                               ← pošle validované SensorReading do Kafka
│                                  topiku [sensor-data]
│
├── sensor-service/
│   ├── pom.xml                 ← Maven závislosti (PostgreSQL, Hazelcast, 
│   │                              Elasticsearch, Spring Web)
│   └── src/main/java/com/iotmonitor/sensor/
│       ├── SensorApplication.java
│       │                       ← spouští Sensor Service (main metoda)
│       ├── controller/
│       │   └── SensorController.java
│       │                       ← REST endpointy: přidat/odebrat senzor,
│       │                          GET aktuální hodnota, GET historie
│       ├── model/
│       │   ├── Sensor.java     ← datová třída: id, name, type, area
│       │   ├── Area.java       ← datová třída: místnost/zóna serverovny
│       │   └── AlertLimit.java ← datová třída: limit pro daný senzor (např. 75.0°C)
│       ├── service/
│       │   └── SensorService.java
│       │                       ← business logika: CRUD senzorů; @Cacheable
│       │                          cachuje výsledky v Hazelcastu
│       ├── factory/
│       │   └── SensorReadingFactory.java
│       │                       ← vytváří objekty SensorReading ze surových
│       │                          dat (pattern Factory)
│       ├── search/
│       │   └── SensorQueryBuilder.java
│       │                       ← sestavuje Elasticsearch dotazy pro filtrování
│       │                          historických dat (pattern Builder)
│       ├── kafka/
│       │   └── SensorReadingConsumer.java
│       │                       ← čte zprávy z Kafka topiku [sensor-data],
│       │                          ukládá aktuální hodnotu do Hazelcastu
│       │                          a historii do Elasticsearch
│       └── repository/
│           ├── SensorRepository.java
│           │                   ← CRUD operace nad PostgreSQL (senzory, limity)
│           └── SensorSearchRepository.java
│                               ← dotazy do Elasticsearch (historická data)
│
├── alert-service/
│   ├── pom.xml                 ← Maven závislosti (Kafka, PostgreSQL)
│   └── src/main/java/com/iotmonitor/alert/
│       ├── AlertApplication.java
│       │                       ← spouští Alert Service (main metoda)
│       ├── model/
│       │   └── Alert.java      ← datová třída: sensorId, value, limit,
│       │                          timestamp, status
│       ├── service/
│       │   └── AlertService.java
│       │                       ← porovná příchozí hodnotu s limitem;
│       │                          pokud value > limit → vytvoří Alert
│       │                          a uloží ho do PostgreSQL
│       ├── event/
│       │   └── SensorEventPublisher.java
│       │                       ← po vzniku alertu upozorní registrované
│       │                          posluchače uvnitř služby (pattern Observer)
│       └── kafka/
│           ├── SensorConsumer.java
│           │                   ← čte měření z Kafka topiku [sensor-data]
│           │                      a předává je do AlertService
│           └── AlertProducer.java
│                               ← pošle vzniklý Alert do Kafka topiku [alerts]
│
└── notification-service/
    ├── pom.xml                 ← Maven závislosti (Kafka, PostgreSQL, mail)
    └── src/main/java/com/iotmonitor/notification/
        ├── NotificationApplication.java
        │                       ← spouští Notification Service (main metoda)
        ├── model/
        │   └── NotificationLog.java
        │                       ← datová třída: záznam o odeslané notifikaci
        │                          (komu, kdy, jaký alert)
        ├── strategy/
        │   ├── NotificationStrategy.java
        │   │                   ← interface: definuje metodu notify()
        │   │                      (pattern Strategy)
        │   ├── EmailNotificationStrategy.java
        │   │                   ← implementace: zaloguje "would send email
        │   │                      to admin" (simulace odeslání e-mailu)
        │   └── LogNotificationStrategy.java
        │                       ← implementace: pouze zaloguje alert
        │                          do konzole/souboru
        └── kafka/
            └── AlertConsumer.java
                                ← čte Alerty z Kafka topiku [alerts],
                                   vybere správnou NotificationStrategy
                                   a uloží NotificationLog do PostgreSQL
```