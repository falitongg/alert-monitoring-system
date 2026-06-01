#!/usr/bin/env bash
# Verifies the ingestion-service -> Kafka [sensor-data] -> sensor-service consumer pipeline.
# Prereqs: docker compose up -d kafka sensor-db; ingestion (8082) and sensor-service (8081) running.
set -euo pipefail

SENSOR="http://localhost:8081"
INGEST="http://localhost:8082"
SID="temp-001"

echo "==> 1. Register area + sensor (idempotent-ish; ignores 409 on re-run)"
curl -s -o /dev/null -w "  area:   %{http_code}\n" -X POST "$SENSOR/api/areas" \
  -H 'Content-Type: application/json' -d '{"name":"Zone-A","description":"rack row A"}' || true
curl -s -o /dev/null -w "  sensor: %{http_code}\n" -X POST "$SENSOR/api/sensors" \
  -H 'Content-Type: application/json' \
  -d "{\"externalId\":\"$SID\",\"name\":\"Temp A1\",\"type\":\"TEMPERATURE\",\"active\":true}" || true

echo "==> 2. Publish a valid reading to ingestion (expect 202)"
curl -s -o /dev/null -w "  ingest: %{http_code}\n" -X POST "$INGEST/api/ingest/data" \
  -H 'Content-Type: application/json' \
  -d "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":21.5}"

echo "==> 3. Publish a reading for an UNKNOWN sensor (expect 202 from ingestion, then skipped by consumer)"
curl -s -o /dev/null -w "  ingest: %{http_code}\n" -X POST "$INGEST/api/ingest/data" \
  -H 'Content-Type: application/json' \
  -d '{"sensorId":"ghost-999","type":"TEMPERATURE","value":99.9}'

echo "==> 4. Wait for async consumption..."
sleep 3

echo "==> 5. Read current value back from sensor-service (proves consumer persisted it)"
RESP="$(curl -s -w '\n%{http_code}' "$SENSOR/api/sensors/$SID/current")"
BODY="$(echo "$RESP" | head -n1)"
CODE="$(echo "$RESP" | tail -n1)"
echo "  GET /current -> $CODE"
echo "  body: $BODY"

echo "==> 6. Confirm the unknown sensor produced no reading (expect 404)"
curl -s -o /dev/null -w "  ghost /current -> %{http_code} (404 = correctly skipped)\n" \
  "$SENSOR/api/sensors/ghost-999/current"

echo
if [ "$CODE" = "200" ] && echo "$BODY" | grep -q '"value":21.5'; then
  echo "RESULT: PASS - pipeline ingestion -> kafka -> sensor-service works."
else
  echo "RESULT: FAIL - reading did not arrive. Check sensor-service logs for consumer activity."
  exit 1
fi