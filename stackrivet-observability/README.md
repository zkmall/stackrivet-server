# stackrivet-observability

Observability primitives for the StackRivet monolith: traceId correlation, Spring Boot Actuator wiring, Prometheus metrics, and an opt-in OpenTelemetry pipeline.

Aligned with the platform observability baseline: traceId correlation, actuator
health/metrics, Prometheus scrape output, and an opt-in OpenTelemetry profile.

## What this module gives you

| Capability | Always on | Profile-gated |
|---|---|---|
| `X-Trace-Id` request filter + `MDC.traceId` for every log line | ✅ (`TraceIdFilter`) | — |
| `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus` on the management port | ✅ | — |
| Micrometer → Prometheus scrape format at `/actuator/prometheus` | ✅ (`micrometer-registry-prometheus`) | — |
| Micrometer Tracing → OpenTelemetry SDK | — | `otel` |
| OTLP HTTP exporter (traces + metrics) to a local Collector | — | `otel` |
| Docker Compose with OTel Collector + Prometheus | — | manual `docker compose up` |

The base build always exposes the Prometheus scrape endpoint so an ops team can scrape directly without running a Collector. Adding the `otel` profile turns on the OTLP pipeline for cases where you want full distributed traces or a vendor backend.

## Quick start: scrape Prometheus directly

```bash
# 1. Start the server (any data profile; otel profile NOT required).
STACKRIVET_PROFILE=dev mvn -pl stackrivet-app spring-boot:run

# 2. Verify metrics flow.
curl -s http://127.0.0.1:9090/actuator/prometheus | head
# Expected: # HELP jvm_memory_used_bytes ... # TYPE ... gauge
```

Actuator endpoints are served on the separate management port
(`STACKRIVET_MANAGEMENT_PORT`, default `9090`) and bind to `127.0.0.1` by
default. In production, expose that port only through a private network path,
service mesh policy or reverse-proxy authentication.

## Full pipeline: OTel Collector + Prometheus dashboard

```bash
# 1. Boot the Collector + Prometheus scaffold.
cd stackrivet-server/stackrivet-observability/docker/otel-collector
docker compose up -d

# 2. Start the app with the OTel profile composed onto your data profile.
STACKRIVET_PROFILE=dev,otel mvn -pl stackrivet-app spring-boot:run

# 3. Drive some traffic.
curl -X POST -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"stackrivet2026"}' \
  http://localhost:8080/api/v1/auth/login
```

Then open:

- <http://localhost:19090> — Prometheus UI. Check `Status → Targets`; both `stackrivet-app` and `otel-collector` should be `UP`.
- <http://localhost:55679/debug/servicez> — Collector zPages (live pipeline state, dropped batch counts, exporter errors).
- Collector container logs (`docker logs stackrivet-otel-collector`) — `debug` exporter prints incoming spans.

## Configuration knobs

| Env var | Default | What it controls |
|---|---|---|
| `STACKRIVET_OTEL_ENDPOINT` | `http://localhost:4318/v1/traces` | OTLP traces URL. |
| `STACKRIVET_OTEL_METRICS` | `true` | Export Micrometer metrics via OTLP (in addition to the Prometheus scrape endpoint). Set `false` if your stack only scrapes. |
| `STACKRIVET_OTEL_METRICS_ENDPOINT` | `http://localhost:4318/v1/metrics` | OTLP metrics URL. |
| `STACKRIVET_OTEL_SAMPLING` | `1.0` (dev) | Span sampling probability. Production should set `0.05`–`0.1`. |

## Hardening checklist (production)

- Keep `/actuator/*` on the separate management port and reachable only from
  inside the trusted runtime network.
- Replace the `debug` exporter in `collector-config.yaml` with your vendor backend (Tempo, Honeycomb, Datadog…).
- Set `STACKRIVET_OTEL_SAMPLING` low; spans cost RAM in the Collector and money in vendor backends.
- Add `bearertokenauth` extension to the Collector if scrapes traverse untrusted networks.
- Pin Collector + Prometheus image SHAs in the `docker-compose.yml` (current pins are dev-friendly major versions).

## Files

```
stackrivet-observability/
├── pom.xml                                          # actuator + prometheus + otel-bridge + otlp exporter
├── src/main/java/.../trace/TraceIdFilter.java       # X-Trace-Id + MDC.traceId per request
├── docker/otel-collector/
│   ├── docker-compose.yml                           # Collector + Prometheus dev scaffold
│   ├── collector-config.yaml                        # OTLP receiver → debug + prometheus exporters
│   └── prometheus.yaml                              # scrape config (app + collector)
└── README.md
```

Application-level wiring (`management.tracing.*`, `management.otlp.*`) lives in `stackrivet-app/src/main/resources/application-otel.yml` — keep this module's `pom.xml` declarative-only.
