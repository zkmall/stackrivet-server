# SnailJob live e2e harness

Reproducible SnailJob 2.0 server for `SnailJobLiveIT` (the live end-to-end test of the
StackRivet SnailJob adapter). Kept out of the default build — opt-in via `-Dsnailjob.live=true`.

## Why a custom image

`opensnail/snail-job:2.0.0` bundles JDK 17 but its `app.jar` is compiled for Java 21
(`UnsupportedClassVersionError` on its own JRE). `Dockerfile` copies the jar onto an
`eclipse-temurin:21-jre` base so it actually boots.

## Run

```bash
cd src/test/resources/snailjob-e2e
./run.sh        # fetch DDL, build image, start MySQL + server, wait for gRPC :17888
```

Then, from the repo root, run the IT (client advertises `host.docker.internal` so the
containerized server can call back into the IT's gRPC server on the host):

```bash
mvn -pl stackrivet-scheduler-snailjob test \
  -Dtest=SnailJobLiveIT -Dsnailjob.live=true \
  -Dsnailjob.client.host=host.docker.internal \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, server log `Task executed successfully ... "it-echo ran with {msg=live}"`,
`sj_job_task.task_status=3`.

Tear down: `docker compose down -v`.

## Networking note

`snail-job.host` = the address the client registers for the server's callback channel:
- server **on host** + IT on host → `127.0.0.1` (the IT default).
- server **in this compose** + IT on host → `host.docker.internal` (pass `-Dsnailjob.client.host=...`).

If the client registers an unreachable address the server logs
`UNAVAILABLE: Network closed` / `TRANSIENT_FAILURE` and the dispatch never lands.

## CI

A CI job can: `./run.sh` (or `docker compose up -d --build` after fetching the DDL) →
run the IT command above → `docker compose down -v`. The default `mvn test` skips the IT
(`@EnabledIfSystemProperty(snailjob.live=true)`), so unit builds stay infra-free.
