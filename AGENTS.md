# StackRivet Server Agent Guide

This is the public, tool-neutral guide for AI agents and contributors working in
`stackrivet-server`. Read this before changing code.

## Read First

1. `README.md` for module layout and local startup.
2. `docs/development-standards.md` for coding, testing and CI rules.
3. `llms.txt` for the machine-readable repo map.
4. Public product docs at `https://stackrivet.zkthink.com/docs` when you need
   user-facing concepts or edition boundaries.

`CLAUDE.md` is an optional Claude Code memory file. It must not contradict this
guide.

## Architecture Rules

- StackRivet is a modular monolith on JDK 21 + Spring Boot 4.
- Keep the layer direction: Controller -> Service -> Domain -> Mapper.
- Controllers return DTO/VO wrapped in `R<T>` or `PageR<T>`, never persistence
  entities.
- `stackrivet-common` must stay independent from all other StackRivet modules.
- Demos do not leak into core modules.
- Cross-module reads go through explicit SPI interfaces, not direct mapper calls.

## Security Rules

- Protected endpoints are default-deny and must declare `@PreAuthorize`.
- Declare permissions in `module.manifest.json` before using them in code.
- Never log passwords, tokens, access keys, signed URLs or secrets.
- Login brute-force protection is lockout-based. Captcha fields are not part of
  the default Community login flow.
- File access must go through Asset Service permission checks; business tables
  store `asset_id`, not raw URLs.

## Data And Integrations

- All schema changes go through Flyway migrations.
- Table names use the `sr_` prefix unless the module is an explicit demo table.
- List APIs paginate and cap `pageSize` at 200.
- Use framework/JDK utilities first. Avoid grab-bag utility libraries such as
  Hutool in the default distribution.
- `stackrivet-cli` currently ships `doctor` only. Only document implemented CLI
  commands.

## Verification

Run the smallest relevant gate first, then widen:

```bash
mvn -pl stackrivet-<module> -am test
mvn -pl stackrivet-app test -Dtest=ArchitectureTest
mvn verify
```

For API changes, also start the app and check OpenAPI:

```bash
mvn -pl stackrivet-app spring-boot:run
curl -H "Authorization: Bearer $TOKEN" http://127.0.0.1:8080/v3/api-docs
```

## PR Standard

- Keep PRs focused and reviewable.
- Cite the public issue/RFC or doc section that justifies non-trivial changes.
- Include a reproducible `Verified:` block in commit messages or PR notes.

## Repository Remotes

Public docs may show GitHub/Gitee clone URLs for Community users. When working
inside an existing checkout, never infer push or merge targets from documentation;
inspect `git remote -v` and follow the configured remote for that workspace or
the maintainer's explicit instruction.

Public contribution rules such as "open a PR" or "do not push main" are for
community collaboration. In a maintainer checkout, if the authenticated user
explicitly asks you to commit or push `main`, follow the current user instruction
and the configured remote after normal verification.
