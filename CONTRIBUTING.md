# Contributing to stackrivet-server

Thanks for considering a contribution. This file covers the **backend** Maven multi-module project. The frontend lives in the sibling repo `stackrivet-admin-ui`; public product docs are published at <https://stackrivet.zkthink.com/docs>.

## 1 · Before you start

Read these in order:

1. `AGENTS.md` — universal AI / contributor guide for this backend repo.
2. `docs/development-standards.md` — Java, security, tests, CI and dependency rules.
3. `llms.txt` — compact machine-readable repo map.
4. This repo's `CLAUDE.md` — optional Claude Code memory, subordinate to `AGENTS.md`.
5. Public docs at <https://stackrivet.zkthink.com/docs> when you need user-facing concepts or edition boundaries.

For non-trivial features, link the public issue/RFC or doc section that justifies the change. External contributors should be able to submit a reviewable PR using public context only.

## 2 · Local setup

```bash
# Pre-reqs: JDK 21 Temurin + Maven 3.9+ + Docker Desktop (for compose)
git clone https://github.com/zkmall/stackrivet-server.git
cd stackrivet-server

cp .env.example .env
vim .env                                    # fill in real values

# Option A · local Docker stack
docker compose up -d mysql postgres redis minio

# Option B · Aliyun RDS + Tair (no local install)
export STACKRIVET_PROFILE=aliyun

set -a && source .env && set +a
mvn -pl stackrivet-app -am package -DskipTests
java -jar stackrivet-app/target/stackrivet-app-*.jar --spring.profiles.active=$STACKRIVET_PROFILE
```

Default admin: `admin / stackrivet2026`. **Rotate before exposing the instance**.

## 3 · Branch + commit

- Branch: `feature/<short-slug>` · `fix/<slug>` · `hotfix/<slug>` · `docs/<slug>` · `chore/<slug>` · `refactor/<slug>`.
- Slug ≤ 20 chars, lowercase, hyphen-separated. Branch lifespan ≤ 3 days.
- PR ≤ 500 LOC (split into stacked PRs if larger).
- Commit format = Conventional Commits + `Verified:` line. Type whitelist: `feat fix refactor docs test chore perf ci build revert merge`.

```
<type>(<scope>): <imperative subject ≤ 70 chars>

- specific change 1 (cite the public issue/RFC or doc section where relevant)
- specific change 2

Verified: <reproducible evidence>
- mvn -pl stackrivet-<module> test → BUILD SUCCESS
- curl -s http://127.0.0.1:9090/actuator/health → {"status":"UP"}

Co-Authored-By: <tool name> <noreply@example.com>
```

Forbidden in commit body: "should work", "basically done", "improved code quality", or any phrase that can't be backed by a reproducible command.

## 4 · Verify before opening a PR

Minimum gate (always):

```bash
mvn -B verify                              # all modules · unit + IT tests
mvn -pl stackrivet-app test -Dtest=ArchitectureTest   # ArchUnit boundaries
```

Security gate (whenever auth / data permission / file upload / OpenAPI surface changes):

- Every protected endpoint has `@PreAuthorize("hasAuthority('xxx:xxx:xxx')")` and a matching entry in `module.manifest.json`.
- No password / token / secret appears in logs.
- Default-deny: anything outside the explicit `permitAll()` list returns 401 (missing token) or 403 (insufficient authority).

Design gate (whenever the module exposes a Controller or new endpoint):

- Controller returns `R<T>` or `R<PageR<T>>` — never `Entity`.
- Every endpoint has springdoc `@Operation` + `@ApiResponse` annotations.

## 5 · Proposal workflow

Non-trivial features go through a public issue/RFC **before** code. The proposal should include:

- Why the change is needed.
- Public API, schema, security or behavior impact.
- Non-goals.
- Verification commands.

Small fixes (typo, single-line bug, comment edit) can skip the proposal step.

## 6 · Forbidden actions

- Commit `.env` or any file containing real credentials.
- Push directly to `main` (always go through PR).
- Force-push to `main` (or any shared branch).
- Skip pre-commit hooks (`--no-verify`).
- Return raw `Entity` to the frontend.
- Bypass `Service` to call `Mapper` from `Controller`.
- Hard-code Chinese strings in `*.java` source (use i18n message bundles).
- `System.out.println` for production logging (use SLF4J).
- Add a new abstraction without a public issue/RFC, ADR or clear PR note justifying it.

## 7 · Reporting issues

If you find a security issue, **do not open a public issue**. Email the maintainers privately (contact in repo `README.md`).

For functional bugs, open a GitHub or Gitee issue with: minimal reproduction steps, expected vs actual, server log excerpt with `traceId`, and the relevant public doc/API section if you know it.

## 8 · License

By contributing you agree your contribution is licensed under the Apache License 2.0 (see `LICENSE`).
