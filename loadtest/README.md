# StackRivet load tests

Lightweight [k6](https://k6.io) scripts that exercise the platform's hot path. Per `roadmap-90days-task-breakdown.md §6 W4-09` ("k6 / Gatling 可跑登录、菜单、用户列表") and `architecture-governance.md §10 #5` (perf SLA).

We picked k6 over Gatling for three reasons:

1. **Single binary, no JVM.** Local devs already have plenty of Java in the loop; the load tool should not need its own.
2. **JavaScript scripts.** Same language as the admin-ui, so the frontend team can author scenarios without learning Scala.
3. **First-class CI integration.** `k6 cloud` and `xk6-output-prometheus-remote` integrate cleanly with the `otel` profile (W4-08).

## Install

```bash
brew install k6                 # macOS
# or
sudo apt-get install k6         # Debian/Ubuntu
# or
docker run -it --rm grafana/k6 run /scripts/smoke.js   # zero-install
```

## Scripts

| File | Scenario | SLA thresholds |
|---|---|---|
| `smoke.js` | login → /me → /users → /roles → /menus/tree | p95 < 800 ms per endpoint, error rate < 1 % |

## Run

```bash
# 1. One-shot smoke against a freshly-started backend.
cd stackrivet-server
k6 run loadtest/smoke.js

# 2. Sustained load — 10 virtual users for 5 minutes.
k6 run --vus 10 --duration 5m loadtest/smoke.js

# 3. Against a remote staging environment.
BASE_URL=http://staging.internal:8080 \
  STACKRIVET_USER=qa \
  STACKRIVET_PASS=hunter2 \
  k6 run loadtest/smoke.js

# 4. Ramp profile (warmup → steady → cooldown).
k6 run \
  --stage 30s:10 \
  --stage 2m:30 \
  --stage 30s:0 \
  loadtest/smoke.js
```

## Reading the report

```
✓ login HTTP 2xx
✓ login envelope code=0
✓ login returns JWT
✓ auth/me HTTP 2xx
…

█ THRESHOLDS
  sr_errors..................................: 0.00%  ✓ 0   ✗ 0
  http_req_duration{group:::auth_login}.....: avg=42.3ms  min=…  med=…  max=…  p(90)=…  p(95)=…  ✓
  …
```

A red `✗` next to a threshold means the SLA was violated. Investigate via `/actuator/prometheus` (request rate, latency histogram) or the OTel Collector pipeline (W4-08 README).

## Output forwarding (optional)

Pipe results to the running OTel Collector for long-term retention:

```bash
K6_PROMETHEUS_RW_SERVER_URL=http://127.0.0.1:9090/api/v1/write \
  k6 run -o experimental-prometheus-rw loadtest/smoke.js
```

Then graph in the local Prometheus dashboard at <http://localhost:9090>.

## Authoring new scenarios

- Mirror the `smoke.js` shape: one `group()` per endpoint, latency `Trend()` + `errorRate Rate()`, `checkOk()` helper that validates both HTTP status and the StackRivet `R<T>` envelope (`code === "0"`).
- Per `engineering-standards.md §3.4`, every new protected endpoint should ship a smoke check here within the same PR.
- Keep VUs and duration as `__ENV` overrides; do not bake stage profiles into the script.
