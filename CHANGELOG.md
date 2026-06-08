# Changelog

All notable changes to StackRivet Server are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.0] - 2026-06-09

First open-source Community Edition release.

### Added
- Modular-monolith backend on JDK 21 and Spring Boot 4, with ArchUnit-enforced
  module boundaries.
- System module: user, department, post, role, menu, dictionary and parameter
  management with RBAC and data-scope permissions.
- Audit module: operation, login and exception logs.
- Asset Service: metadata model with pluggable storage adapters and
  permission-checked, signed access (business tables store `asset_id`, not URLs).
- Governed code generator that emits backend and admin UI for new modules.
- Import/export (Excel/CSV), an async task state machine, an observability
  profile (Actuator/Micrometer/OpenTelemetry), a plugin manifest registry and a
  thin CLI.
- Optional SnailJob 2.0 scheduler adapter (opt-in; not a core dependency).
- Dual-database Flyway baseline for MySQL 8.4 and PostgreSQL 18.
- Apache-2.0 license, security policy and Contributor Covenant code of conduct.

[Unreleased]: https://github.com/zkmall/stackrivet-server/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/zkmall/stackrivet-server/releases/tag/v1.0.0
