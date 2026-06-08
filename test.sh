#!/usr/bin/env bash
# NSS server-room monitoring — consolidated end-to-end test.
# Runs auth/RBAC, REST CRUD, ingestion validation, the event-driven SAGA
# (ingest -> Kafka -> alert -> notification), and the Hazelcast / Elasticsearch
# read side, with PASS/FAIL counters.
#
# Usage (Git Bash / WSL, NOT PowerShell):
#   chmod +x nss_e2e_test.sh
#   ./nss_e2e_test.sh
#   START_INFRA=0 ./nss_e2e_test.sh        # skip docker compose up
#   RUN_DB=0 RUN_KAFKA=0 ./nss_e2e_test.sh # skip docker-exec checks
#
# Prereq: the 5 Spring services must already be running on the host
# (this script cannot start them — launch them from the IDE / mvn first).

set -u
# ---- windows fix for git bash -----------------------------------------------
export MSYS_NO_PATHCONV=1
# ---- config (override via env) ----------------------------------------------
GW="${GW:-http://localhost:8080}"
ES="${ES:-http://localhost:9200}"
ADMIN="${ADMIN:-admin:admin}"
USER="${USER_CRED:-user:user}"
KAFKA_CTR="${KAFKA_CTR:-nss-kafka}"
ALERT_CTR="${ALERT_CTR:-nss-alert-db}"
NOTI_CTR="${NOTI_CTR:-nss-notification-db}"
ES_IMAGE="${ES_IMAGE:-docker.elastic.co/elasticsearch/elasticsearch:9.0.0}"

START_INFRA="${START_INFRA:-1}"   # docker compose up infra + ES
RUN_DB="${RUN_DB:-1}"             # psql checks via docker exec
RUN_KAFKA="${RUN_KAFKA:-1}"       # direct Kafka checks via docker exec

SENSOR_ID="A3"
AREA_NAME="ServerRoom"
THRESHOLD=30

JADM=(-u "$ADMIN" -H 'Content-Type: application/json')
JUSR=(-u "$USER"  -H 'Content-Type: application/json')

# ---- helpers ----------------------------------------------------------------
PASS=0; FAIL=0
ok(){   echo "  [PASS] $1"; PASS=$((PASS+1)); }
ko(){   echo "  [FAIL] $1"; FAIL=$((FAIL+1)); }
info(){ echo "  [INFO] $1"; }
banner(){ echo; echo "=== $1 ==="; }

# status_eq EXPECTED LABEL curl-args...
status_eq(){
  local exp="$1" label="$2"; shift 2
  local code; code="$(curl -sS -o /dev/null -w '%{http_code}' "$@")"
  [ "$code" = "$exp" ] && ok "$label (HTTP $code)" || ko "$label: expected $exp, got $code"
}

# first numeric "id":N from stdin
json_id(){ grep -o '"id":[0-9][0-9]*' | head -1 | grep -o '[0-9][0-9]*'; }

# ---- 0. infrastructure ------------------------------------------------------
if [ "$START_INFRA" = "1" ]; then
  banner "0. Infra (docker compose)"
  if docker compose up -d kafka sensor-db alert-db notification-db elasticsearch 2>/dev/null; then
    info "compose up (incl. elasticsearch)"
  else
    info "elasticsearch not in compose — starting infra without it, then docker run ES"
    docker compose up -d kafka sensor-db alert-db notification-db
    docker rm -f nss-elasticsearch >/dev/null 2>&1 || true
    docker run -d --name nss-elasticsearch -p 9200:9200 \
      -e discovery.type=single-node -e xpack.security.enabled=false \
      -e "ES_JAVA_OPTS=-Xms512m -Xmx512m" "$ES_IMAGE" >/dev/null
    # Linux/WSL only: sudo sysctl -w vm.max_map_count=262144  (if ES refuses to start)
  fi
  info "waiting for Elasticsearch..."
  for _ in $(seq 1 40); do curl -sf "$ES" >/dev/null 2>&1 && { ok "ES reachable"; break; }; sleep 2; done
fi

# ---- gateway readiness (services must be up) --------------------------------
banner "Gateway readiness"
gw_up=0
for _ in $(seq 1 30); do
  code="$(curl -sS -o /dev/null -w '%{http_code}' "$GW/api/alerts/active" 2>/dev/null || true)"
  case "$code" in 200|401|403) gw_up=1; break;; esac
  sleep 2
done
if [ "$gw_up" != 1 ]; then
  echo "[ABORT] Gateway not reachable at $GW — start the 5 services first"
  echo "        (KAFKA_BOOTSTRAP_SERVERS=localhost:19092 mvn spring-boot:run per module)."
  exit 1
fi
ok "gateway reachable"

# ---- 1. auth / RBAC ---------------------------------------------------------
banner "1. Auth / RBAC"
status_eq 401 "no credentials -> 401" "$GW/api/alerts/active"
status_eq 200 "admin GET alerts -> 200" -u "$ADMIN" "$GW/api/alerts/active"
status_eq 200 "user GET alerts -> 200"  -u "$USER"  "$GW/api/alerts/active"
status_eq 403 "user POST sensor -> 403" "${JUSR[@]}" \
  -X POST -d '{"externalId":"X9","name":"x","type":"TEMPERATURE"}' "$GW/api/sensors"

# ---- 2. setup data (admin) --------------------------------------------------
banner "2. Setup data"
AREA_ID="$(curl -sS "${JADM[@]}" -d "{\"name\":\"$AREA_NAME\",\"description\":\"main\"}" "$GW/api/areas" | json_id)"
AREA_ID="${AREA_ID:-1}"; info "areaId=$AREA_ID"
LIMIT_ID="$(curl -sS "${JADM[@]}" -d "{\"name\":\"temp-$THRESHOLD\",\"type\":\"TEMPERATURE\",\"threshold\":$THRESHOLD}" "$GW/api/limits" | json_id)"
LIMIT_ID="${LIMIT_ID:-1}"; info "limitId=$LIMIT_ID"

status_eq 201 "create sensor $SENSOR_ID" "${JADM[@]}" -X POST \
  -d "{\"externalId\":\"$SENSOR_ID\",\"name\":\"Rack A\",\"type\":\"TEMPERATURE\",\"areaId\":$AREA_ID,\"active\":true}" \
  "$GW/api/sensors"
status_eq 200 "attach limit -> publishes limit-changes" "${JADM[@]}" \
  -X PATCH "$GW/api/sensors/$SENSOR_ID/alert-limit/$LIMIT_ID"
info "waiting for alert-service to persist the limit snapshot..."
sleep 3

# ---- 3. ingestion + SAGA ----------------------------------------------------
banner "3. Ingestion + event-driven SAGA"
status_eq 400 "ingest missing value -> 400" "${JADM[@]}" \
  -X POST -d "{\"sensorId\":\"$SENSOR_ID\",\"type\":\"TEMPERATURE\"}" "$GW/api/ingest/data"
status_eq 202 "ingest BELOW limit -> 202" "${JADM[@]}" \
  -X POST -d "{\"sensorId\":\"$SENSOR_ID\",\"type\":\"TEMPERATURE\",\"value\":10}" "$GW/api/ingest/data"
status_eq 202 "ingest ABOVE limit -> 202" "${JADM[@]}" \
  -X POST -d "{\"sensorId\":\"$SENSOR_ID\",\"type\":\"TEMPERATURE\",\"value\":80}" "$GW/api/ingest/data"

info "waiting for alert + notification..."
ALERT_ID=""
for _ in $(seq 1 6); do
  body="$(curl -sS -u "$ADMIN" "$GW/api/alerts/active")"
  if echo "$body" | grep -q "\"sensorId\":\"$SENSOR_ID\""; then
    ALERT_ID="$(echo "$body" | json_id)"; break
  fi
  sleep 2
done
[ -n "$ALERT_ID" ] && ok "alert created for $SENSOR_ID (id=$ALERT_ID)" || ko "no active alert for $SENSOR_ID"

# ---- 4. read side: Hazelcast ------------------------------------------------
banner "4. Read side — Hazelcast"
status_eq 200 "current reading ($SENSOR_ID)" -u "$ADMIN" "$GW/api/sensors/$SENSOR_ID/current"
avg="$(curl -sS -u "$ADMIN" "$GW/api/sensors/areas/averages")"
echo "$avg" | grep -q "$AREA_NAME" && ok "area averages contain $AREA_NAME" || ko "area averages missing $AREA_NAME (got: $avg)"

# ---- 5. read side: Elasticsearch --------------------------------------------
banner "5. Read side — Elasticsearch"
info "waiting for ES refresh..."
hit=0
for _ in $(seq 1 6); do
  s="$(curl -sS -u "$USER" "$GW/api/sensors/history/search?type=TEMPERATURE")"
  if [ -n "$s" ] && [ "$s" != "[]" ]; then hit=1; break; fi
  sleep 2
done
[ "$hit" = 1 ] && ok "ES search type=TEMPERATURE non-empty" || ko "ES search returned empty (ES down or not indexed)"
status_eq 200 "ES search type+area" -u "$USER" "$GW/api/sensors/history/search?type=TEMPERATURE&area=$AREA_NAME"
status_eq 200 "ES history by id"   -u "$USER" "$GW/api/sensors/$SENSOR_ID/history"

# ---- 6. resolve alert -------------------------------------------------------
banner "6. Resolve alert"
if [ -n "$ALERT_ID" ]; then
  r="$(curl -sS -u "$ADMIN" -X PATCH "$GW/api/alerts/$ALERT_ID/resolve")"
  echo "$r" | grep -q 'RESOLVED' && ok "alert $ALERT_ID resolved" || ko "resolve failed (got: $r)"
else
  info "skip resolve (no alert id)"
fi

# ---- 7. DB checks -----------------------------------------------------------
if [ "$RUN_DB" = "1" ]; then
  banner "7. DB checks (psql)"
  if docker exec "$ALERT_CTR" psql -U alert_user -d alert_db \
       -c "SELECT id,sensor_id,value,threshold,status FROM alerts;" \
       -c "SELECT sensor_id,type,threshold FROM alert_limit_snapshots;" 2>/dev/null; then
    ok "alert_db query"
  else ko "alert_db query failed"; fi
  if docker exec "$NOTI_CTR" psql -U notification_user -d notification_db \
       -c "SELECT id,alert_id,recipient,channel,status FROM notification_logs ORDER BY id DESC LIMIT 5;" 2>/dev/null; then
    ok "notification_logs query"
  else ko "notification_logs query failed"; fi
  info "ES index sample:"; curl -sS "$ES/sensor-readings/_search?size=3" || true; echo
fi

# ---- 8. direct Kafka checks -------------------------------------------------
if [ "$RUN_KAFKA" = "1" ]; then
  banner "8. Direct Kafka"
  info "last messages on [alerts]:"
  docker exec "$KAFKA_CTR" /opt/kafka/bin/kafka-console-consumer.sh \
    --bootstrap-server localhost:9092 --topic alerts --from-beginning --timeout-ms 4000 2>/dev/null || true
  info "inject alert directly (isolates notification-service):"
  echo "{\"alertId\":999,\"sensorId\":\"$SENSOR_ID\",\"type\":\"TEMPERATURE\",\"value\":99,\"threshold\":$THRESHOLD,\"createdAt\":\"2026-06-08T12:00:00Z\"}" \
    | docker exec -i "$KAFKA_CTR" /opt/kafka/bin/kafka-console-producer.sh \
        --bootstrap-server localhost:9092 --topic alerts 2>/dev/null \
    && ok "produced synthetic alert (check notification console)" || ko "kafka produce failed"
fi

# ---- summary ----------------------------------------------------------------
banner "Summary"
echo "  PASS=$PASS  FAIL=$FAIL"
[ "$FAIL" -eq 0 ]