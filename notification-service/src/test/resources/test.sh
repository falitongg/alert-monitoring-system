#!/usr/bin/env bash
# End-to-end test: API Gateway -> Ingestion -> Kafka -> Alert -> Kafka -> Notification.
# Prereqs: kafka, sensor-db, alert-db, notification-db up; all 5 services running
#          on host with KAFKA_BOOTSTRAP_SERVERS=localhost:19092.
set -euo pipefail

GW="http://localhost:8080"
AUTH="admin:admin"            # ADMIN role: required for /api/limits and /api/sensors
SID="temp-e2e-1"
THRESHOLD=30.0
OVER_VALUE=45.0               # > threshold -> must create an alert

json() { curl -s -u "$AUTH" -H 'Content-Type: application/json' "$@"; }

echo "==> 1. Create alert limit (TEMPERATURE, threshold=$THRESHOLD)"
LIMIT_ID="$(json -X POST "$GW/api/limits" \
  -d "{\"name\":\"e2e-temp-limit\",\"type\":\"TEMPERATURE\",\"threshold\":$THRESHOLD}" \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)"
echo "   limitId=$LIMIT_ID"

echo "==> 2. Create active sensor"
json -o /dev/null -w "   sensor: %{http_code}\n" -X POST "$GW/api/sensors" \
  -d "{\"externalId\":\"$SID\",\"name\":\"E2E Temp\",\"type\":\"TEMPERATURE\",\"active\":true}"

echo "==> 3. Attach limit to sensor (publishes limit-changes -> alert-service snapshot)"
json -o /dev/null -w "   attach: %{http_code}\n" \
  -X PATCH "$GW/api/sensors/$SID/alert-limit/$LIMIT_ID"

echo "==> 4. Wait for alert-service to consume the limit..."
sleep 3

echo "==> 5. Ingest a reading ABOVE the limit (expect 202)"
json -o /dev/null -w "   ingest: %{http_code}\n" -X POST "$GW/api/ingest/data" \
  -d "{\"sensorId\":\"$SID\",\"type\":\"TEMPERATURE\",\"value\":$OVER_VALUE}"

echo "==> 6. Wait for async SAGA (alert -> alerts topic -> notification)..."
sleep 4

echo "==> 7. Verify the alert exists (GET /api/alerts/active)"
json -w "\n   alerts: %{http_code}\n" "$GW/api/alerts/active"

echo
echo "NOW CHECK:"
echo "  - notification-service console: line '[EMAIL -> ...] alert ... $SID ... $OVER_VALUE > $THRESHOLD'"
echo "  - DB: psql -h localhost -p 5435 -U notification_user -d notification_db \\"
echo "          -c 'SELECT alert_id, recipient, channel, status, timestamp FROM notification_logs;'"