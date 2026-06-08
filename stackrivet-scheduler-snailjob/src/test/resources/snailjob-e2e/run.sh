#!/usr/bin/env bash
# Bring up a reproducible SnailJob 2.0 server (MySQL + server on JDK 21) for SnailJobLiveIT.
# Usage: ./run.sh   (then run the IT as printed at the end)
set -euo pipefail
cd "$(dirname "$0")"

DDL="sql/01_schema.sql"
DDL_URL="https://raw.githubusercontent.com/aizuda/snail-job/vsj2.0.0/doc/sql/snail_job_mysql.sql"
if [ ! -f "$DDL" ]; then
  echo "==> Fetching SnailJob vsj2.0.0 DDL"
  curl -fsSL "$DDL_URL" -o "$DDL"
fi

echo "==> Building JDK21 server image + starting stack"
docker compose up -d --build

echo "==> Waiting for SnailJob gRPC :17888"
for i in $(seq 1 60); do
  if (exec 3<>/dev/tcp/127.0.0.1/17888) 2>/dev/null; then echo "    ready (~$((i*2))s)"; break; fi
  sleep 2
done

cat <<'EOF'

==> SnailJob server up:
    console  : http://localhost:18080/snail-job
    grpc     : 127.0.0.1:17888
    mysql    : 127.0.0.1:13306  (root/root, db snail_job)

==> Run the live e2e (client advertises host.docker.internal so the containerized
    server can call back into the IT's gRPC server on the host):

    mvn -pl stackrivet-scheduler-snailjob test \
      -Dtest=SnailJobLiveIT -Dsnailjob.live=true \
      -Dsnailjob.client.host=host.docker.internal \
      -Dsurefire.failIfNoSpecifiedTests=false

==> Tear down:  docker compose down -v
EOF
