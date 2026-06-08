# Pull request

## Summary

<!-- One-paragraph description. Link the public issue/RFC or docs section this PR satisfies. -->

## Changes

- [ ] Backend
- [ ] Frontend
- [ ] Migration (Flyway)
- [ ] Configuration
- [ ] Docs
- [ ] AI engineering rules
- [ ] CI / build

## Verification

<!-- Paste reproducible command output that proves the change works. -->

```bash
# e.g.
mvn verify
# BUILD SUCCESS, total time XX
cd ../stackrivet-admin-ui && pnpm typecheck && pnpm build
# 0 errors, dist built
```

## Source citation

- Public issue/RFC:
- Public docs section:
- ADR / design note, if any:

## Checklist

- [ ] `mvn verify` passes locally
- [ ] `pnpm typecheck` and `pnpm build` pass locally
- [ ] New protected endpoints have `@PreAuthorize` (or equivalent)
- [ ] No raw `Entity` returned to frontend
- [ ] No hard-coded color / spacing / font in `.vue` / `.scss` (must use `tokens.scss`)
- [ ] No secrets, `.env`, or credentials committed
- [ ] Tests added for new behavior
- [ ] Audit log entries added for sensitive operations
- [ ] OpenAPI annotations present for new endpoints
- [ ] Module manifest updated if permissions / menus / migrations changed
- [ ] CLAUDE.md / AGENTS.md updated if project rules changed
