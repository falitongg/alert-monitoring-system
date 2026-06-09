#!/usr/bin/env bash
# Comprehensive black-box test harness for the NSS monitoring system.
# Covers: API Gateway auth/RBAC, REST CRUD (areas/limits/sensors/alerts),
# ingestion validation, end-to-end SAGA, direct Kafka I/O, read-side queries.
#
# Run from Git Bash / WSL with the stack up:
#   - infra:  docker compose up -d kafka sensor-db alert-db notification-db
#   - host services: api-gateway:8080, sensor:8081, ingestion:8082,
#                    alert:8083, notification:8084  (KAFKA_BOOTSTRAP_SERVERS=localhost:19092)
#
# Git Bash note: MSYS path rewriting would corrupt the in-container /opt/... paths.
export MSYS_NO_PATHCONV=1
export MSYS2_ARG_CONV_EXCL='*'

GW="${GW:-http://localhost:8080}"
KAFKA_CTR="${KAFKA_CTR:-nss-kafka}"
KAFKA_IN="localhost:9092"          # broker address as seen inside the kafka container
ADMIN="admin:admin"
USER="user:user"
TS="$(date +%s)"                   # unique suffix so the script is re-runnable
SID="sensor-$TS"
GHOST="ghost-$TS"

PASS=0; FAIL=0
hr() { printf '%s\n' "------------------------------------------------------------"; }
section() { echo; hr; echo "## $1"; hr; }

# req METHOD PATH CREDS [BODY] -> sets global RESP_CODE and RESP_BODY
req() {
  local method="$1" path="$2" creds="$3" body="${4:-}"
  local out
  if [ -n "$body" ]; then
    out="$(curl -s -u "$creds" -X "$method" "$GW$path" \
      -H 'Content-Type: application/json' -d "$body" -w $'\n%{http_code}')"
  else
    out="$(curl -s -u "$creds" -X "$method" "$GW$path" -w $'\n%{http_code}')"
  fi
  RESP_CODE="${out##*$'\n'}"
  RESP_BODY="${out%$'\n'*}"
}

# req_noauth METHOD PATH -> no credentials (for 401 checks)
req_noauth() {
  local out; out="$(curl -s -X "$1" "$GW$2" -w $'\n%{http_code}')"
  RESP_CODE="${out##*$'\n'}"; RESP_BODY="${out%$'\n'*}"
}

# expect WANT LABEL  (compares against last RESP_CODE)
expect() {
  if [ "$RESP_CODE" = "$1" ]; then
    printf '  PASS  [%s] %s\n' "$RESP_CODE" "$2"; PASS=$((PASS+1))
  else
    printf '  FAIL  expected %s, got %s — %s\n' "$1" "$RESP_CODE" "$2"; FAIL=$((FAIL+1))
    [ -n "$RESP_BODY" ] && printf '        body: %s\n' "$RESP_BODY"
  fi
}

# first numeric "id" value in the last response body
json_id() { echo "$RESP_BODY" | grep -o '"id":[0-9]*' | head -1 | grep -o '[0-9]*'; }

kafka_produce() { # TOPIC JSON
  echo "$2" | docker exec -i "$KAFKA_CTR" /opt/kafka/bin/kafka-console-producer.sh \
    --bootstrap-server "$KAFKA_IN" --topic "$1" >/dev/null 2>&1 \
    && echo "  -> produced to [$1]: $2" || echo "  !! produce to [$1] failed (is $KAFKA_CTR up?)"
}
kafka_dump() { # TOPIC
  echo "  topic [$1] contents:"
  docker exec "$KAFKA_CTR" /opt/kafka/bin/kafka-console-consumer.sh \
    --bootstrap-server "$KAFKA_IN" --topic "$1" --from-beginning --timeout-ms 4000 2>/dev/null \
    | sed 's/^/    /' || echo "    (could not read)"
}

# ===========================================================================
section "0. Preflight"
req GET "/api/alerts" "$ADMIN"
if [ "$RESP_CODE" = "000" ]; then
  echo "  Gateway not reachable at $GW — start the services first. Aborting."; exit 1
fi
echo "  Gateway reachable (GET /api/alerts -> $RESP_CODE)"
docker ps --format '{{.Names}}' 2>/dev/null | grep -q "$KAFKA_CTR" \
  && echo "  Kafka container '$KAFKA_CTR' is running" \
  || echo "  WARNING: Kafka container '$KAFKA_CTR' not found — Kafka section will be skipped"

# ===========================================================================
section "1. Authentication & RBAC (API Gateway)"
req_noauth GET "/api/sensors";                 expect 401 "no credentials -> 401 Unauthorized"
req POST "/api/limits" "$USER" '{"name":"x","type":"TEMPERATURE","threshold":1}'
expect 403 "USER cannot create limits (write requires ADMIN) -> 403"
req GET "/api/sensors" "$USER";                expect 200 "USER may read sensors -> 200"
req POST "/api/ingest/data" "$USER" "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":21.0}"
expect 202 "USER may ingest data (authenticated) -> 202"

# ===========================================================================
section "2. REST CRUD — Area / Limit / Sensor (ADMIN)"
req POST "/api/areas" "$ADMIN" '{"name":"Zone-'"$TS"'","description":"rack row"}'
expect 201 "create area"; AREA_ID="$(json_id)"; echo "        areaId=$AREA_ID"

req POST "/api/limits" "$ADMIN" '{"name":"temp-'"$TS"'","type":"TEMPERATURE","threshold":30.0}'
expect 201 "create alert limit"; LIMIT_ID="$(json_id)"; echo "        limitId=$LIMIT_ID"

req POST "/api/sensors" "$ADMIN" \
  "{\"externalId\":\"$SID\",\"name\":\"Temp $TS\",\"type\":\"TEMPERATURE\",\"active\":true}"
expect 201 "create sensor"

req GET "/api/sensors/$SID" "$ADMIN";          expect 200 "get sensor by id"
req PATCH "/api/sensors/$SID/area/$AREA_ID" "$ADMIN";        expect 200 "assign area to sensor"
req PATCH "/api/sensors/$SID/alert-limit/$LIMIT_ID" "$ADMIN";expect 200 "assign limit to sensor (publishes limit-changes UPSERT)"
req GET "/api/sensors" "$ADMIN";               expect 200 "list sensors"
req PUT "/api/limits/$LIMIT_ID" "$ADMIN" '{"name":"temp-'"$TS"'","type":"TEMPERATURE","threshold":35.0}'
expect 200 "update limit threshold (35.0)"

# ===========================================================================
section "3. Ingestion validation (POST /api/ingest/data)"
req POST "/api/ingest/data" "$ADMIN" "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":22.5}"
expect 202 "valid reading -> 202 Accepted"
req POST "/api/ingest/data" "$ADMIN" '{"sensorId":"","type":"TEMPERATURE","value":1.0}'
expect 400 "blank sensorId -> 400"
req POST "/api/ingest/data" "$ADMIN" "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\"}"
expect 400 "missing value -> 400"
req POST "/api/ingest/data" "$ADMIN" "{\"sensorId\":\"$SID\",\"type\":\"PLASMA\",\"value\":1.0}"
expect 400 "unknown sensor type -> 400"

# ===========================================================================
section "4. End-to-end SAGA via REST (limit assigned above; threshold=35)"
echo "  giving alert-service time to apply the limit snapshot..."; sleep 3
req POST "/api/ingest/data" "$ADMIN" "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":20.0}"
expect 202 "reading BELOW limit (20<35) -> 202, should NOT create alert"
req POST "/api/ingest/data" "$ADMIN" "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":80.0}"
expect 202 "reading ABOVE limit (80>35) -> 202, should create alert + notification"
echo "  waiting for async SAGA (alert -> alerts topic -> notification)..."; sleep 4
req GET "/api/alerts/active" "$ADMIN";          expect 200 "list active alerts"
ALERT_ID="$(echo "$RESP_BODY" | grep -o '"id":[0-9]*' | head -1 | grep -o '[0-9]*')"
echo "        first active alertId=$ALERT_ID"
echo "  >>> CHECK notification-service console for: [EMAIL -> ...] ... $SID ... 80.0 > 35.0"
if [ -n "$ALERT_ID" ]; then
  req PATCH "/api/alerts/$ALERT_ID/resolve" "$ADMIN"; expect 200 "resolve alert $ALERT_ID"
else
  echo "  FAIL  no active alert found — SAGA broke upstream (check alert-service / limit snapshot)"; FAIL=$((FAIL+1))
fi

# ===========================================================================
section "5. Read-side (Hazelcast current / history)"
req GET "/api/sensors/$SID/current" "$ADMIN";   echo "  current -> $RESP_CODE : $RESP_BODY"
req GET "/api/sensors/$SID/history" "$ADMIN";    echo "  history -> $RESP_CODE"

# ===========================================================================
section "6. Direct Kafka communication"
if docker ps --format '{{.Names}}' 2>/dev/null | grep -q "$KAFKA_CTR"; then
  KSID="kafka-$TS"
  echo "  6a. limit-changes UPSERT (alert-service should store a snapshot for $KSID)"
  kafka_produce "limit-changes" "{\"sensorId\":\"$KSID\",\"type\":\"TEMPERATURE\",\"threshold\":40.0,\"operation\":\"UPSERT\"}"
  sleep 3
  echo "  6b. sensor-data above the just-set limit (should yield an alert)"
  kafka_produce "sensor-data" "{\"sensorId\":\"$KSID\",\"type\":\"TEMPERATURE\",\"value\":95.0,\"timestamp\":\"2026-06-02T19:00:00\"}"
  sleep 3
  echo "  6c. alerts directly (isolates notification-service)"
  kafka_produce "alerts" "{\"alertId\":99901,\"sensorId\":\"$KSID\",\"type\":\"TEMPERATURE\",\"value\":99.0,\"threshold\":40.0,\"createdAt\":\"2026-06-02T19:00:00Z\"}"
  sleep 2
  echo "  >>> CHECK notification-service console for alertId 99901"
  kafka_dump "sensor-data"
  kafka_dump "alerts"
  kafka_dump "limit-changes"
else
  echo "  SKIPPED (Kafka container not found)"
fi

# ===========================================================================
section "7. Negative CRUD cases"
req POST "/api/sensors" "$ADMIN" "{\"externalId\":\"$SID\",\"name\":\"dup\",\"type\":\"TEMPERATURE\",\"active\":true}"
expect 409 "duplicate externalId -> 409 Conflict"
req GET "/api/sensors/$GHOST" "$ADMIN";          expect 404 "get unknown sensor -> 404"
req DELETE "/api/limits/99999999" "$ADMIN";      expect 404 "delete unknown limit -> 404"
req GET "/api/sensors/$GHOST/current" "$ADMIN";  expect 404 "current of unknown sensor -> 404"

# ===========================================================================
section "8. Cleanup"
req DELETE "/api/sensors/$SID" "$ADMIN";         expect 204 "delete sensor"
req DELETE "/api/limits/$LIMIT_ID" "$ADMIN";     expect 204 "delete limit"
req DELETE "/api/areas/$AREA_ID" "$ADMIN";       expect 204 "delete area"

# ===========================================================================
section "Summary"
echo "  PASS=$PASS  FAIL=$FAIL"
echo "  (Notification deliveries are stdout-only: confirm them in the notification-service console.)"
[ "$FAIL" -eq 0 ] && echo "  RESULT: ALL ASSERTED CHECKS PASSED" || echo "  RESULT: SOME CHECKS FAILED"
exit "$FAIL"