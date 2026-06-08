// StackRivet — k6 smoke load test.
//
// Covers the 5 hottest paths a fresh admin will hit in the first minute:
//   1. POST /api/v1/auth/login  → grab JWT
//   2. GET  /api/v1/me     → resolve current user + menu tree
//   3. GET  /api/v1/users       → paginated list
//   4. GET  /api/v1/roles       → paginated list (with menuIds populated)
//   5. GET  /api/v1/menus/tree  → full menu forest
//
// Aligned with roadmap-90days §6 W4-09 ("k6 / Gatling 可跑登录、菜单、用户列表")
// and engineering-standards.md §3.4 — performance baseline lives next to the code.
//
// Usage (one-shot smoke):
//   k6 run loadtest/smoke.js
//
// Usage (steady load, 5 min, 10 concurrent):
//   k6 run --vus 10 --duration 5m loadtest/smoke.js
//
// Usage (point at a non-default host):
//   BASE_URL=http://staging.internal:8080 k6 run loadtest/smoke.js
//
// Pass / fail criteria (SLA per architecture-governance.md §10 #5):
//   - 95th percentile latency < 800 ms across every endpoint
//   - error rate < 1 %

import http from "k6/http";
import { check, group, sleep } from "k6";
import { Rate, Trend } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://127.0.0.1:8080";
const USERNAME = __ENV.STACKRIVET_USER || "admin";
const PASSWORD = __ENV.STACKRIVET_PASS || "stackrivet2026";

const loginLatency = new Trend("sr_login_ms", true);
const listLatency  = new Trend("sr_list_ms",  true);
const errorRate    = new Rate("sr_errors");

export const options = {
  // Default: one-shot smoke. Override on CLI for sustained load.
  vus: 1,
  iterations: 1,
  thresholds: {
    "http_req_duration{group:::auth_login}":        ["p(95)<800"],
    "http_req_duration{group:::auth_me}":           ["p(95)<400"],
    "http_req_duration{group:::list_users}":        ["p(95)<800"],
    "http_req_duration{group:::list_roles}":        ["p(95)<800"],
    "http_req_duration{group:::menu_tree}":         ["p(95)<800"],
    sr_errors: ["rate<0.01"],
  },
};

function jsonHeaders(token) {
  return {
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  };
}

function checkOk(res, name) {
  const okHttp = res.status === 200 || res.status === 201;
  const body = (() => {
    try { return res.json(); } catch { return null; }
  })();
  const okEnvelope = body && body.code === "0";
  const passed = check(res, {
    [`${name} HTTP 2xx`]: () => okHttp,
    [`${name} envelope code=0`]: () => okEnvelope,
  });
  errorRate.add(!passed);
  return body;
}

export default function () {
  let token;

  group("auth_login", () => {
    const res = http.post(
      `${BASE_URL}/api/v1/auth/login`,
      JSON.stringify({ username: USERNAME, password: PASSWORD }),
      jsonHeaders()
    );
    loginLatency.add(res.timings.duration);
    const body = checkOk(res, "login");
    token = body && body.data && body.data.accessToken;
    check(null, { "login returns JWT": () => Boolean(token) });
  });

  if (!token) {
    errorRate.add(true);
    return;
  }

  group("auth_me", () => {
    const res = http.get(`${BASE_URL}/api/v1/me`, jsonHeaders(token));
    checkOk(res, "auth/me");
  });

  group("list_users", () => {
    const res = http.get(`${BASE_URL}/api/v1/users?page=1&pageSize=20`, jsonHeaders(token));
    listLatency.add(res.timings.duration);
    checkOk(res, "users");
  });

  group("list_roles", () => {
    const res = http.get(`${BASE_URL}/api/v1/roles?page=1&pageSize=20`, jsonHeaders(token));
    listLatency.add(res.timings.duration);
    checkOk(res, "roles");
  });

  group("menu_tree", () => {
    const res = http.get(`${BASE_URL}/api/v1/menus/tree`, jsonHeaders(token));
    listLatency.add(res.timings.duration);
    checkOk(res, "menu_tree");
  });

  // Small pause between iterations so a sustained-load run doesn't slam
  // the JIT before the warmup window. Sustained load should override
  // VUs/duration on the CLI to dominate this.
  sleep(0.2);
}
