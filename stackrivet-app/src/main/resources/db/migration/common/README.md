# `db/migration/common`

Dialect-neutral Flyway migrations live here. Flyway loads this directory **and**
the active vendor directory (`db/migration/mysql` or `db/migration/postgresql`),
configured by `spring.flyway.locations` in `application.yml`.

Put a migration here only when its SQL runs unchanged on both MySQL and
PostgreSQL — for example permission/menu seeds for a generated module, where:

- booleans use the `TRUE` / `FALSE` keywords (valid on both MySQL `TINYINT(1)`
  and PostgreSQL `BOOLEAN`) — never `1` / `0` integer literals;
- `status` and similar flags are stored as strings.

Anything that needs vendor-specific DDL (column types, index syntax, etc.) goes
into the matching vendor directory instead, as `V<n>__<name>.sql` in each.

The code generator emits its permission seed (`<module>_permissions.sql`) for
this directory; see `stackrivet-generator`.
