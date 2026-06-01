!!!для локального тестирования Kafka нужно добавлять `KAFKA_BOOTSTRAP_SERVERS=localhost:19092` в локальные переменные ВСЕХ микросервисов

# Monitorování serverovny
 - 3 typy senzorů — teplota, vlhkost, ping

 - bash skript každou sekundu posílá náhodná data
pokud hodnota překročí limit → vytvoří se alert, zaloguje se, odešle email

 - admin přes Postman: přidat/odebrat senzor, konfigurovat pojmenované/sdílené limity alertů
 - user přes Postman: zobrazit aktivní alerty a data senzorů

 - Architektura:
request → Nginx (:80, round-robin) → API Gateway (2 instance, Basic Auth) → Mikroslužby (událostmi řízená komunikace pomocí Kafka)

 - 4 mikrosluzby

## Normal data flow:
```text
1. Bash skript
   └─► POST /api/ingest/data {"sensorId":"A3", "type":"TEMPERATURE", "value": 22.5}

2. API Gateway (:8080)
   └─► vidí /api/ingest/** → přeposílá do Ingestion Service

3. Ingestion Service (:8082)
   ├─ ValidatedSensorReadingDecorator ověří, že value není null a typ je platný
   └─► SensorProducer pošle SensorReadingInterface do Kafka topiku [sensor-data]

4. Alert Service (:8083)
   ├─ SensorConsumer čte z Kafka [sensor-data]
   ├─ AlertService si bleskově vytáhne limit z lokální Hazelcast mapy
   ├─ AlertService porovná 22.5 < limit 75.0 → vše v pořádku
   └─ nic se nestane ✅

5. Sensor Service (:8081)
   ├─ SensorReadingConsumer čte z Kafka [sensor-data]
   ├─► Hazelcast Map: sensorId="A3" → 22.5°C  (cachování aktuální hodnoty)
   └─► Elasticsearch: ukládá pro historii
```
## Alert data flow
```text
3. Ingestion Service
   └─► Kafka [sensor-data]: {"sensorId":"A3", "value": 81.0}

4. Alert Service
   ├─ SensorConsumer přečte zprávu
   ├─ AlertService načte limit z Hazelcast mapy (synchronizováno přes Kafka [limits])
   ├─ AlertService: 81.0 > limit 75.0 → ALERT!
   ├─ uloží Alert do PostgreSQL
   ├─ SensorEventPublisher upozorní posluchače (Observer)
   └─► AlertProducer pošle Alert do Kafka topiku [alerts]

5. Notification Service (:8084)
   ├─ AlertConsumer čte z Kafka [alerts] a předá lokální Alert DTO do NotificationService
   ├─ NotificationService zavolá NotificationStrategy.notify(Alert)
   ├─ EmailNotificationStrategy se pokusí odeslat e-mail a vrátí boolean výsledek
   └─► NotificationService uloží NotificationLog se statusem SENT/FAILED do PostgreSQL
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
│       │   ├── SensorReadingInterface.java 
│       │   │                   ← interface pro data senzoru
│       │   └── SensorReading.java
│       │                       ← implementace datové třídy
│       ├── validation/
│       │   └── ValidatedSensorReadingDecorator.java
│       │                       ← obalí SensorReadingInterface a zkontroluje, že
│       │                          value není null a typ je platný (Decorator)
│       └── kafka/
│           └── SensorProducer.java
│                               ← pošle data přes KafkaTemplate do Kafka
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
│       │                       ← REST endpointy: CRUD operace a data
│       ├── model/
│       │   ├── Sensor.java     ← datová třída: id, name, typ + vazba na Area a AlertLimit
│       │   ├── Area.java       ← datová třída: místnost/zóna serverovny
│       │   ├── AlertLimit.java ← datová třída: pojmenovaný limit (např. 75.0°C)
│       │   ├── SensorReading.java ← abstraktní třída pro naměřená data
│       │   └── TemperatureReading.java, HumidityReading.java, PingReading.java 
│       │                       ← konkrétní typy implementující měření
│       ├── service/
│       │   └── SensorService.java
│       │                       ← business logika: CRUD senzorů, zápis do DB, cache v Hazelcastu
│       ├── factory/
│       │   └── SensorReadingFactory.java
│       │                       ← vytváří objekty SensorReading (pattern FactoryMethod)
│       ├── search/
│       │   └── SensorQueryBuilder.java
│       │                       ← sestavuje Elasticsearch dotazy (pattern Builder)
│       ├── kafka/
│       │   ├── SensorReadingConsumer.java
│       │   │                   ← čte zprávy z Kafka topiku [sensor-data]
│       │   └── LimitProducer.java
│       │                       ← odesílá změny v limitech do Kafka topiku [limits]
│       └── repository/
│           ├── SensorRepository.java
│           │                   ← CRUD operace nad PostgreSQL
│           └── SensorSearchRepository.java
│                               ← dotazy do Elasticsearch (historická data)
│
├── alert-service/
│   ├── pom.xml                 ← Maven závislosti (Kafka, PostgreSQL, Hazelcast)
│   └── src/main/java/com/iotmonitor/alert/
│       ├── AlertApplication.java
│       │                       ← spouští Alert Service (main metoda)
│       ├── model/
│       │   ├── Alert.java      ← datová třída: obsahuje enum StatusType (ACTIVE, RESOLVED)
│       │   └── SensorReading.java
│       │                       ← lokální DTO s ořezanými atributy (sensorId, value)
│       ├── service/
│       │   └── AlertService.java
│       │                       ← načítá limity z distribuované mapy (Hazelcast),
│       │                          porovná hodnoty a vytvoří Alert v PostgreSQL
│       ├── event/
│       │   └── SensorEventPublisher.java
│       │                       ← upozorní posluchače přes pattern Observer
│       └── kafka/
│           ├── SensorConsumer.java
│           │                   ← čte měření z Kafka topiku [sensor-data]
│           ├── LimitConsumer.java
│           │                   ← čte změny limitů z Kafka topiku [limits]
│           │                      a ihned je ukládá do Hazelcast clusteru
│           └── AlertProducer.java
│                               ← pošle vzniklý Alert do Kafka topiku [alerts]
│
└── notification-service/
    ├── pom.xml                 ← Maven závislosti (Kafka, PostgreSQL, mail)
    └── src/main/java/com/iotmonitor/notification/
        ├── NotificationApplication.java
        │                       ← spouští Notification Service (main metoda)
        ├── model/
        │   ├── NotificationLog.java
        │   │                   ← datová třída (entity): záznam o odeslané notifikaci
        │   ├── NotificationStatus.java
        │   │                   ← enum: stav odeslání (SENT, FAILED)
        │   └── Alert.java      ← lokální DTO nesoucí data o alertu
        ├── service/
        │   └── NotificationService.java
        │                       ← business logika: řídí odeslání a zápis do logu
        ├── strategy/
        │   ├── NotificationStrategy.java
        │   │                   ← interface: metoda notify(Alert) vracející boolean
        │   ├── EmailNotificationStrategy.java
        │   │                   ← pokusí se odeslat e-mail a vrátí výsledek
        │   └── LogNotificationStrategy.java
        │                       ← zaloguje alert do konzole a vrátí výsledek
        └── kafka/
            └── AlertConsumer.java
                                ← čte DTO z topiku [alerts] a předá do NotificationService
```