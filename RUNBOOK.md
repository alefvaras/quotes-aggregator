# Quotes Aggregator — Operations Runbook

**Service:** quotes-aggregator  
**Namespace:** `quotes`  
**Owner:** Engineering Team  
**On-call channel:** #quotes-alerts  

---

## 1. Incident Severity Classification

| Severity | Condition | Response SLA |
|----------|-----------|-------------|
| P1 Critical | Service down, 0% success rate | 15 min |
| P2 High | Error rate > 5% or p95 > 2s | 30 min |
| P3 Medium | Error rate 1–5%, circuit breaker open | 2 hrs |
| P4 Low | Elevated latency, non-critical alerts | Next business day |

---

## 2. Key Observability Links

- **Grafana Dashboard:** `https://grafana.internal/d/quotes-aggregator`
- **Prometheus Metrics:** `/actuator/prometheus`
- **Health Endpoint:** `/actuator/health`
- **Kubernetes:** `kubectl -n quotes get pods`

### Key metrics to monitor
```
# Error rate
rate(http_server_requests_seconds_count{uri="/api/v1/quotes",status=~"5.."}[5m])

# p95 latency
histogram_quantile(0.95, rate(quotes_create_seconds_bucket[5m]))

# Circuit breaker state
resilience4j_circuitbreaker_state{name="quoteService"}

# Idempotent requests
rate(quotes_idempotent_total[5m])
```

---

## 3. Common Incidents & Procedures

### 3.1 Circuit Breaker Open

**Symptoms:** HTTP 503, `circuit_breaker.fallbacks.total` counter rising.

**Steps:**
1. Check circuit breaker state:
   ```
   GET /actuator/health → resilience4j.circuitBreakers.quoteService.status
   ```
2. Check DB connectivity (see section 3.2).
3. Wait for the half-open window (default: 10s) — circuit auto-recovers.
4. If it doesn't recover, check pod logs:
   ```bash
   kubectl -n quotes logs -l app=quotes-aggregator --tail=200 | grep -i "circuit\|error"
   ```
5. Force pod restart if DB is healthy but circuit won't close:
   ```bash
   kubectl -n quotes rollout restart deployment/quotes-aggregator
   ```

---

### 3.2 Database Connection Issues

**Symptoms:** `HikariPool-1 - Connection is not available`, HTTP 500/503.

**Steps:**
1. Check DB pod:
   ```bash
   kubectl -n quotes get pod -l app=postgres
   kubectl -n quotes logs -l app=postgres --tail=100
   ```
2. Verify secrets are correct:
   ```bash
   kubectl -n quotes get secret quotes-db-secret -o yaml
   ```
3. Test connectivity from app pod:
   ```bash
   kubectl -n quotes exec -it <pod> -- \
     psql "postgresql://$DB_USER:$DB_PASSWORD@$DB_HOST:5432/$DB_NAME" -c "SELECT 1;"
   ```
4. Check HikariCP pool exhaustion (increase `maximum-pool-size` if needed):
   ```
   hikaricp_connections_active / hikaricp_connections_max
   ```
5. If DB is down, scale down service to 0 replicas to stop error cascade:
   ```bash
   kubectl -n quotes scale deployment/quotes-aggregator --replicas=0
   ```

---

### 3.3 Kafka Lag / Event Publishing Failures

**Symptoms:** `publishQuoteIssued failed` in logs, consumers behind.

**Steps:**
1. Check producer errors in logs:
   ```bash
   kubectl -n quotes logs -l app=quotes-aggregator | grep "Failed to publish"
   ```
2. Check Kafka broker health:
   ```bash
   kubectl -n kafka get pods
   ```
3. Check consumer group lag (using kafka-consumer-groups.sh):
   ```bash
   kafka-consumer-groups.sh \
     --bootstrap-server kafka-service:9092 \
     --describe --group quote-processors
   ```
4. If Kafka is down: event publishing is async and non-blocking (app continues to serve).
   Quotes are saved to DB. Events will fail silently and need replay.
5. To replay missed events, run the catch-up SQL and re-publish:
   ```sql
   SELECT * FROM quotes WHERE created_at > :last_processed_at ORDER BY created_at;
   ```

---

### 3.4 High Memory / CPU

**Symptoms:** OOMKilled pods, HPA at max replicas.

**Steps:**
1. Check current HPA status:
   ```bash
   kubectl -n quotes get hpa quotes-aggregator-hpa
   ```
2. Check heap usage via `/actuator/metrics/jvm.memory.used`.
3. If OOMKilled, increase memory limits in `k8s/deployment.yaml` and redeploy.
4. Enable GC logging temporarily:
   ```bash
   kubectl -n quotes set env deployment/quotes-aggregator \
     JAVA_TOOL_OPTIONS="-Xlog:gc:file=/tmp/gc.log:time,uptime,level,tags"
   ```

---

## 4. Rollback Procedure

### Rollback to previous image
```bash
# Find previous revision
kubectl -n quotes rollout history deployment/quotes-aggregator

# Rollback
kubectl -n quotes rollout undo deployment/quotes-aggregator
# or to specific revision:
kubectl -n quotes rollout undo deployment/quotes-aggregator --to-revision=<N>

# Verify
kubectl -n quotes rollout status deployment/quotes-aggregator
```

### Rollback via Azure DevOps pipeline
1. Navigate to Pipelines → `quotes-aggregator`
2. Find the last known-good build
3. Click **Rerun** → select the **DeployProd** stage only

---

## 5. Useful kubectl commands

```bash
# Watch pods
kubectl -n quotes get pods -w

# Describe a pod (events, resource usage)
kubectl -n quotes describe pod <pod-name>

# Stream logs from all pods
kubectl -n quotes logs -l app=quotes-aggregator -f --max-log-requests=10

# Port-forward for local debugging
kubectl -n quotes port-forward svc/quotes-aggregator-svc 8080:80

# Check resource usage
kubectl -n quotes top pods -l app=quotes-aggregator
```

---

## 6. Escalation Contacts

| Role | Contact | Channel |
|------|---------|---------|
| On-call Engineer | PagerDuty rotation | #quotes-alerts |
| Platform/Infra | @infra-team | #platform |
| DBA | @db-team | #database |
| Kafka Admin | @kafka-team | #kafka-ops |
| Engineering Manager | @eng-manager | Direct message |
