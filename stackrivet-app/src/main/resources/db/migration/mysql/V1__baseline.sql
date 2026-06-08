-- StackRivet · V1__baseline.sql · MySQL
-- Consolidated baseline — the single authoritative schema for a fresh install.
-- A fresh database applies just this one file; later changes ship as new versioned migrations.

-- ===== system_base.sql =====
-- StackRivet · system_base.sql · MySQL 8.x
--
-- System foundation tables aligned with database-erd.md §4-§5 and §12.
-- 11 tables: user, dept, post, role, menu, user_role, role_menu, user_post,
--            dict_type, dict_item, param.
-- ID is VARCHAR(32) (snowflake or equivalent distributed string ID).
-- All audit-capable tables carry created_at / updated_at / created_by / updated_by / deleted / deleted_at.
-- Tenant pre-allocation: every primary table has tenant_id (default 'default' for the Community single-tenant path).
-- Charset utf8mb4 + InnoDB; ON UPDATE CURRENT_TIMESTAMP for updated_at.

-- ---------------------------------------------------------------------------
-- sr_sys_user  · users
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_user (
    id              VARCHAR(32)   NOT NULL                                       COMMENT 'Snowflake ID',
    tenant_id       VARCHAR(32)   NOT NULL DEFAULT 'default'                     COMMENT 'Tenant (single-tenant Community = default)',
    username        VARCHAR(64)   NOT NULL                                       COMMENT 'Login name',
    password_hash   VARCHAR(255)  NOT NULL                                       COMMENT 'BCrypt or Argon2id hash',
    nickname        VARCHAR(64)   NOT NULL                                       COMMENT 'Display name',
    email           VARCHAR(128)                                                 COMMENT 'Email',
    mobile          VARCHAR(32)                                                  COMMENT 'Mobile number',
    avatar_asset_id VARCHAR(32)                                                  COMMENT 'FK to sr_asset.id (nullable)',
    dept_id         VARCHAR(32)                                                  COMMENT 'FK to sr_sys_dept.id',
    status          VARCHAR(16)   NOT NULL DEFAULT 'active'                      COMMENT 'active / disabled / locked',
    last_login_at   TIMESTAMP     NULL                                           COMMENT 'Last successful login',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      VARCHAR(32),
    updated_by      VARCHAR(32),
    deleted         TINYINT(1)    NOT NULL DEFAULT 0                             COMMENT 'Soft delete flag',
    deleted_at      TIMESTAMP     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_tenant_username (tenant_id, username),
    KEY idx_user_dept   (dept_id),
    KEY idx_user_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='System users';

-- ---------------------------------------------------------------------------
-- sr_sys_dept  · departments (tree)
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_dept (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    parent_id   VARCHAR(32)                                                       COMMENT 'NULL = root',
    name        VARCHAR(128)  NOT NULL,
    code        VARCHAR(64)                                                       COMMENT 'Optional dept code',
    sort_order  INT           NOT NULL DEFAULT 0,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    KEY idx_dept_parent (parent_id),
    UNIQUE KEY uk_dept_tenant_code (tenant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Departments (tree)';

-- ---------------------------------------------------------------------------
-- sr_sys_post  · posts (job titles)
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_post (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    sort_order  INT           NOT NULL DEFAULT 0,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_tenant_code (tenant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Posts (job titles)';

-- ---------------------------------------------------------------------------
-- sr_sys_role  · roles
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_role (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    data_scope  VARCHAR(16)   NOT NULL DEFAULT 'self'                            COMMENT 'all / dept / dept_tree / self',
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_tenant_code (tenant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Roles';

-- ---------------------------------------------------------------------------
-- sr_sys_menu  · menus / buttons / API permissions (unified)
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_menu (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    parent_id   VARCHAR(32)                                                       COMMENT 'NULL = root',
    type        VARCHAR(16)   NOT NULL                                            COMMENT 'dir / menu / button / api',
    title       VARCHAR(128)  NOT NULL,
    path        VARCHAR(255)                                                      COMMENT 'Frontend route',
    component   VARCHAR(255)                                                      COMMENT 'Frontend component path',
    permission  VARCHAR(128)                                                      COMMENT 'e.g. system:user:create',
    icon        VARCHAR(64),
    sort_order  INT           NOT NULL DEFAULT 0,
    visible     TINYINT(1)    NOT NULL DEFAULT 1,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_menu_parent (parent_id),
    UNIQUE KEY uk_menu_permission (tenant_id, permission)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Menus / buttons / API permissions';

-- ---------------------------------------------------------------------------
-- Junction tables
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_user_role (
    user_id    VARCHAR(32) NOT NULL,
    role_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id),
    KEY idx_user_role_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='User-role assignments';

CREATE TABLE sr_sys_role_menu (
    role_id    VARCHAR(32) NOT NULL,
    menu_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id, menu_id),
    KEY idx_role_menu_menu (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Role-menu/button/API grants';

CREATE TABLE sr_sys_user_post (
    user_id    VARCHAR(32) NOT NULL,
    post_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, post_id),
    KEY idx_user_post_post (post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='User-post assignments';

-- ---------------------------------------------------------------------------
-- Dictionaries
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_dict_type (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    remark      VARCHAR(255),
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_type_tenant_code (tenant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Dictionary types';

CREATE TABLE sr_sys_dict_item (
    id            VARCHAR(32)   NOT NULL,
    dict_type_id  VARCHAR(32)   NOT NULL,
    label         VARCHAR(128)  NOT NULL,
    value         VARCHAR(128)  NOT NULL,
    color         VARCHAR(32)                                                     COMMENT 'Frontend tag color hint',
    sort_order    INT           NOT NULL DEFAULT 0,
    status        VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_dict_item_type (dict_type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Dictionary items';

-- ---------------------------------------------------------------------------
-- Parameters
-- ---------------------------------------------------------------------------
CREATE TABLE sr_sys_param (
    id           VARCHAR(32)   NOT NULL,
    tenant_id    VARCHAR(32)   NOT NULL DEFAULT 'default',
    `key`        VARCHAR(128)  NOT NULL                                          COMMENT 'Parameter key',
    value        TEXT,
    value_type   VARCHAR(16)   NOT NULL DEFAULT 'string'                         COMMENT 'string / number / boolean / json',
    scope        VARCHAR(16)   NOT NULL DEFAULT 'system'                         COMMENT 'system / tenant',
    encrypted    TINYINT(1)    NOT NULL DEFAULT 0,
    remark       VARCHAR(255),
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_param_tenant_key (tenant_id, `key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='System parameters';

-- ===== seed_admin.sql =====
-- StackRivet · seed_admin.sql · MySQL
-- Seed the bootstrap super-admin account, the two default roles, the system
-- menus, and the role↔menu grants so a freshly migrated database can log in
-- and start clicking around. CHANGE THE ADMIN PASSWORD ON FIRST LOGIN.
--
-- Default credentials:  admin / stackrivet2026
-- The password_hash is BCrypt(strength=10) of "stackrivet2026":
--   $2a$10$yXLvM/thI8PkbQp5aodYg.xMRhK05.FYdVjnMlMGHRwOOUCcCmrAC
-- Verified via BCryptPasswordEncoder(10).matches("stackrivet2026", hash) == true.

-- ---------------------------------------------------------------------------
-- Roles
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_role (id, tenant_id, code, name, data_scope, status, created_by)
VALUES
  ('R000000001', 'default', 'super_admin', 'Super Administrator', 'all',  'active', 'system'),
  ('R000000002', 'default', 'user',        'Standard User',       'self', 'active', 'system');

-- ---------------------------------------------------------------------------
-- Super-admin user (id 'U000000001')
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_user (id, tenant_id, username, password_hash, nickname, email, status, created_by)
VALUES
  ('U000000001', 'default', 'admin',
   '$2a$10$yXLvM/thI8PkbQp5aodYg.xMRhK05.FYdVjnMlMGHRwOOUCcCmrAC',
   'Administrator', 'admin@stackrivet.local', 'active', 'system');

INSERT INTO sr_sys_user_role (user_id, role_id) VALUES ('U000000001', 'R000000001');

-- ---------------------------------------------------------------------------
-- Base menu tree
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_menu (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000001', 'default', NULL,        'dir',    'Dashboard',         '/dashboard',         'features/dashboard/DashboardView', NULL,                       'dashboard', 10, 1, 'active'),
  ('M000000010', 'default', NULL,        'dir',    'System',            '/system',            NULL,                                NULL,                       'settings',  20, 1, 'active'),
  ('M000000011', 'default', 'M000000010','menu',   'Users',             '/system/users',      'features/system/users/UserList',    'system:user:list',         'users',     11, 1, 'active'),
  ('M000000012', 'default', 'M000000010','menu',   'Roles',             '/system/roles',      'features/system/roles/RoleList',    'system:role:list',         'shield',    12, 1, 'active'),
  ('M000000013', 'default', 'M000000010','menu',   'Departments',       '/system/depts',      'features/system/depts/DeptTree',    'system:dept:list',         'folder',    13, 1, 'active'),
  ('M000000014', 'default', 'M000000010','menu',   'Menus',             '/system/menus',      'features/system/menus/MenuTree',    'system:menu:list',         'list',      14, 1, 'active'),
  ('M000000015', 'default', 'M000000010','menu',   'Dictionaries',      '/system/dicts',      'features/system/dicts/DictList',    'system:dict:list',         'book',      15, 1, 'active'),
  ('M000000016', 'default', 'M000000010','menu',   'Parameters',        '/system/params',     'features/system/params/ParamList',  'system:param:list',        'sliders',   16, 1, 'active'),
  ('M000000020', 'default', NULL,        'dir',    'Audit',             '/audit',             NULL,                                NULL,                       'shield',    30, 1, 'active'),
  ('M000000021', 'default', 'M000000020','menu',   'Operation Logs',    '/audit/operations',  'features/audit/OperationLogList',   'audit:operation:list',     'list',      21, 1, 'active'),
  ('M000000022', 'default', 'M000000020','menu',   'Login Logs',        '/audit/logins',      'features/audit/LoginLogList',       'audit:login:list',         'log-in',    22, 1, 'active'),
  ('M000000023', 'default', 'M000000020','menu',   'Exception Logs',    '/audit/exceptions',  'features/audit/ExceptionLogList',   'audit:exception:list',     'alert',     23, 1, 'active'),
  ('M000000030', 'default', NULL,        'menu',   'Assets',             '/assets',            'features/asset/AssetList',          'asset:asset:list',         'image',     40, 1, 'active'),
  ('M000000040', 'default', NULL,        'menu',   'Code Generator',     '/generator',         'features/generator/GeneratorHome',  'generator:table:list',     'code',      50, 1, 'active'),
  ('M000000050', 'default', NULL,        'menu',   'Async Tasks',        '/tasks',             'features/task/TaskList',            'task:task:list',           'clock',     60, 1, 'active');

-- ---------------------------------------------------------------------------
-- Grant every menu to super_admin
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu;

-- ---------------------------------------------------------------------------
-- A couple of starter dictionaries
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_dict_type (id, tenant_id, code, name, status, remark)
VALUES
  ('D000000001', 'default', 'user_status', 'User status', 'active', 'active / disabled / locked'),
  ('D000000002', 'default', 'role_status', 'Role status', 'active', 'active / disabled');

INSERT INTO sr_sys_dict_item (id, dict_type_id, label, value, color, sort_order, status)
VALUES
  ('I000000001', 'D000000001', 'Active',   'active',   'success', 10, 'active'),
  ('I000000002', 'D000000001', 'Disabled', 'disabled', 'info',    20, 'active'),
  ('I000000003', 'D000000001', 'Locked',   'locked',   'danger',  30, 'active'),
  ('I000000010', 'D000000002', 'Active',   'active',   'success', 10, 'active'),
  ('I000000011', 'D000000002', 'Disabled', 'disabled', 'info',    20, 'active');

-- ===== audit_tables.sql =====
-- StackRivet · audit_tables.sql · MySQL
-- Creates the three audit log tables defined in database-erd.md §6.1 / §6.2 / §6.3.
-- All tables are append-only writes via the stackrivet-audit module's three
-- triggers (operation AOP, login event listener, exception SPI).
-- No write API exposes these tables to the public REST surface.

-- ---------------------------------------------------------------------------
-- §6.1 Operation log · every protected API call
-- ---------------------------------------------------------------------------
CREATE TABLE sr_audit_operation_log (
    id               VARCHAR(32)   NOT NULL                                   COMMENT 'Snowflake-style id with O prefix',
    trace_id         VARCHAR(64)                                              COMMENT 'TraceIdHolder.current() at request entry',
    user_id          VARCHAR(32)                                              COMMENT 'Authenticated user id, nullable for public endpoints',
    username         VARCHAR(64)                                              COMMENT 'Snapshot of username at request time',
    ip               VARCHAR(64)                                              COMMENT 'Client IP (X-Forwarded-For when present, else remote addr)',
    user_agent       VARCHAR(512)                                             COMMENT 'User-Agent header, truncated to 512',
    method           VARCHAR(8)    NOT NULL                                   COMMENT 'HTTP method',
    path             VARCHAR(512)  NOT NULL                                   COMMENT 'Request path (no query string)',
    operation        VARCHAR(255)                                             COMMENT 'Logical operation name (from @Operation summary or method name)',
    operation_type   VARCHAR(32)                                              COMMENT 'create / update / delete / export / import / login',
    request_summary  VARCHAR(512)                                             COMMENT 'Redacted request summary (max 512 chars)',
    response_summary VARCHAR(512)                                             COMMENT 'Redacted response summary',
    success          TINYINT(1)    NOT NULL DEFAULT 1                         COMMENT '1 = 2xx/3xx, 0 = 4xx/5xx',
    error_message    VARCHAR(255)                                             COMMENT 'Brief error message when success=0',
    duration_ms      INT           NOT NULL DEFAULT 0                         COMMENT 'Wall-clock duration',
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_op_created      (created_at),
    KEY idx_audit_op_user         (user_id),
    KEY idx_audit_op_trace        (trace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Operation audit log';

-- ---------------------------------------------------------------------------
-- §6.2 Login log · every login attempt success or failure
-- ---------------------------------------------------------------------------
CREATE TABLE sr_audit_login_log (
    id              VARCHAR(32)   NOT NULL                                    COMMENT 'Snowflake-style id with L prefix',
    trace_id        VARCHAR(64)                                               COMMENT 'TraceIdHolder.current() at login attempt',
    username        VARCHAR(64)   NOT NULL                                    COMMENT 'Submitted username (always present)',
    user_id         VARCHAR(32)                                               COMMENT 'Resolved user id, nullable when login failed',
    ip              VARCHAR(64)                                               COMMENT 'Client IP',
    user_agent      VARCHAR(512)                                              COMMENT 'User-Agent header',
    success         TINYINT(1)    NOT NULL                                    COMMENT '1 = login success, 0 = failure',
    failure_reason  VARCHAR(255)                                              COMMENT 'BadCredentials / Locked / Disabled / etc.',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_login_created   (created_at),
    KEY idx_audit_login_user      (user_id),
    KEY idx_audit_login_username  (username),
    KEY idx_audit_login_success   (success)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Login attempt audit log';

-- ---------------------------------------------------------------------------
-- §6.3 Exception log · uncaught + 5xx business errors
-- ---------------------------------------------------------------------------
CREATE TABLE sr_audit_exception_log (
    id              VARCHAR(32)   NOT NULL                                    COMMENT 'Snowflake-style id with E prefix',
    trace_id        VARCHAR(64)                                               COMMENT 'TraceIdHolder.current() at handler entry',
    exception_type  VARCHAR(255)  NOT NULL                                    COMMENT 'Fully qualified Throwable class name',
    message         VARCHAR(512)                                              COMMENT 'Truncated ex.getMessage()',
    stack_digest    VARCHAR(2048)                                             COMMENT 'First 2 KB of stack trace',
    path            VARCHAR(512)                                              COMMENT 'Request path that triggered the exception',
    user_id         VARCHAR(32)                                               COMMENT 'Authenticated user id, nullable for public endpoints',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_exc_created   (created_at),
    KEY idx_audit_exc_trace     (trace_id),
    KEY idx_audit_exc_type      (exception_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Exception audit log';

-- ===== seed_post_menu.sql =====
-- StackRivet · seed_post_menu.sql · MySQL
-- Adds the `Posts` menu entry under the System group + grants it to the
-- bootstrap super_admin role. The `Departments` menu (M000000013) was
-- already seeded by V002; this fills the gap left for posts.

INSERT INTO sr_sys_menu (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000017', 'default', 'M000000010', 'menu',
   'Posts', '/system/posts',
   'features/system/posts/PostList',
   'system:post:list',
   'briefcase', 17, 1, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
VALUES ('R000000001', 'M000000017');

-- ===== seed_button_permissions.sql =====
-- StackRivet · seed_button_permissions.sql · MySQL
-- Adds button-level permissions (create / update / delete) for every
-- protected list menu seeded in V002 + V004. Each new button row is a
-- child of its parent menu, has no path/component, and a single
-- permission string the admin UI gates buttons on.
--
-- Background: minimum-privilege requires button-level tokens, but
-- V002 only seeded *:list strings. Without this migration the admin UI
-- correctly hides Edit/Delete (auth.hasPermission('system:dict:update')
-- returns false), making every CRUD page effectively read-only.
--
-- ID scheme: parent menu id (e.g. M000000015) + suffix
--   '_C' = create · '_U' = update · '_D' = delete
-- The parent id (~10 chars) + a 2-char suffix stays well within VARCHAR(32).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  -- System / Users
  ('M000000011_C', 'default', 'M000000011', 'button', 'Create user',  NULL, NULL, 'system:user:create',  NULL, 1, 0, 'active'),
  ('M000000011_U', 'default', 'M000000011', 'button', 'Update user',  NULL, NULL, 'system:user:update',  NULL, 2, 0, 'active'),
  ('M000000011_D', 'default', 'M000000011', 'button', 'Delete user',  NULL, NULL, 'system:user:delete',  NULL, 3, 0, 'active'),
  -- System / Roles
  ('M000000012_C', 'default', 'M000000012', 'button', 'Create role',  NULL, NULL, 'system:role:create',  NULL, 1, 0, 'active'),
  ('M000000012_U', 'default', 'M000000012', 'button', 'Update role',  NULL, NULL, 'system:role:update',  NULL, 2, 0, 'active'),
  ('M000000012_D', 'default', 'M000000012', 'button', 'Delete role',  NULL, NULL, 'system:role:delete',  NULL, 3, 0, 'active'),
  -- System / Departments
  ('M000000013_C', 'default', 'M000000013', 'button', 'Create dept',  NULL, NULL, 'system:dept:create',  NULL, 1, 0, 'active'),
  ('M000000013_U', 'default', 'M000000013', 'button', 'Update dept',  NULL, NULL, 'system:dept:update',  NULL, 2, 0, 'active'),
  ('M000000013_D', 'default', 'M000000013', 'button', 'Delete dept',  NULL, NULL, 'system:dept:delete',  NULL, 3, 0, 'active'),
  -- System / Menus
  ('M000000014_C', 'default', 'M000000014', 'button', 'Create menu',  NULL, NULL, 'system:menu:create',  NULL, 1, 0, 'active'),
  ('M000000014_U', 'default', 'M000000014', 'button', 'Update menu',  NULL, NULL, 'system:menu:update',  NULL, 2, 0, 'active'),
  ('M000000014_D', 'default', 'M000000014', 'button', 'Delete menu',  NULL, NULL, 'system:menu:delete',  NULL, 3, 0, 'active'),
  -- System / Dictionaries
  ('M000000015_C', 'default', 'M000000015', 'button', 'Create dict',  NULL, NULL, 'system:dict:create',  NULL, 1, 0, 'active'),
  ('M000000015_U', 'default', 'M000000015', 'button', 'Update dict',  NULL, NULL, 'system:dict:update',  NULL, 2, 0, 'active'),
  ('M000000015_D', 'default', 'M000000015', 'button', 'Delete dict',  NULL, NULL, 'system:dict:delete',  NULL, 3, 0, 'active'),
  -- System / Parameters
  ('M000000016_C', 'default', 'M000000016', 'button', 'Create param', NULL, NULL, 'system:param:create', NULL, 1, 0, 'active'),
  ('M000000016_U', 'default', 'M000000016', 'button', 'Update param', NULL, NULL, 'system:param:update', NULL, 2, 0, 'active'),
  ('M000000016_D', 'default', 'M000000016', 'button', 'Delete param', NULL, NULL, 'system:param:delete', NULL, 3, 0, 'active'),
  -- System / Posts
  ('M000000017_C', 'default', 'M000000017', 'button', 'Create post',  NULL, NULL, 'system:post:create',  NULL, 1, 0, 'active'),
  ('M000000017_U', 'default', 'M000000017', 'button', 'Update post',  NULL, NULL, 'system:post:update',  NULL, 2, 0, 'active'),
  ('M000000017_D', 'default', 'M000000017', 'button', 'Delete post',  NULL, NULL, 'system:post:delete',  NULL, 3, 0, 'active');

-- Grant every new button row to the bootstrap super_admin role.
INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE type = 'button' AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== seed_sample_data.sql =====
-- StackRivet · sample data so the admin shell isn't empty
-- on first boot. Idempotent via the natural keys (tenant_id, code) /
-- (tenant_id, parent_id, name) — re-applying does no harm.

-- ---------------------------------------------------------------------------
-- Departments · 4-row tree (HQ → Engineering + Sales · Engineering → Backend + Frontend)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sr_sys_dept (id, tenant_id, parent_id, name, code, sort_order, status, created_by)
VALUES
  ('X000000001', 'default', NULL,         'StackRivet HQ', 'HQ',       10, 'active', 'system'),
  ('X000000010', 'default', 'X000000001', 'Engineering',   'ENG',      20, 'active', 'system'),
  ('X000000011', 'default', 'X000000010', 'Backend',       'ENG-BE',   21, 'active', 'system'),
  ('X000000012', 'default', 'X000000010', 'Frontend',      'ENG-FE',   22, 'active', 'system'),
  ('X000000020', 'default', 'X000000001', 'Sales',         'SALES',    30, 'active', 'system');

-- ---------------------------------------------------------------------------
-- Posts · 5 common job titles
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sr_sys_post (id, tenant_id, code, name, sort_order, status, created_by)
VALUES
  ('J000000001', 'default', 'CEO',         'Chief Executive Officer',  10, 'active', 'system'),
  ('J000000002', 'default', 'CTO',         'Chief Technology Officer', 20, 'active', 'system'),
  ('J000000003', 'default', 'ENG_MGR',     'Engineering Manager',      30, 'active', 'system'),
  ('J000000004', 'default', 'BACKEND_DEV', 'Backend Engineer',         40, 'active', 'system'),
  ('J000000005', 'default', 'SALES_REP',   'Sales Representative',     50, 'active', 'system');

-- ---------------------------------------------------------------------------
-- Parameters · operational knobs the admin can flip without redeploy.
-- One row uses encrypted=1 to exercise the redaction code path
-- (SysParamResponse returns "********" for encrypted rows).
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sr_sys_param (id, tenant_id, `key`, value, value_type, scope, encrypted, remark)
VALUES
  ('P000000001', 'default', 'system.brand',           'StackRivet',                    'string',  'system', 0, 'Product brand displayed in admin shell'),
  ('P000000002', 'default', 'system.version',         '0.1.0-M1',                      'string',  'system', 0, 'Current release tag'),
  ('P000000003', 'default', 'system.maintenance',     'false',                         'boolean', 'system', 0, 'Toggle to put the platform into read-only banner mode'),
  ('P000000004', 'default', 'system.uploadMaxMb',     '20',                            'number',  'system', 0, 'Max single-file upload size in megabytes (asset module)'),
  ('P000000005', 'default', 'integrations.smtp.pass', 'changeme-rotate-before-prod',   'string',  'system', 1, 'SMTP credential · masked in API responses');

-- ===== asset.sql =====
-- StackRivet · asset.sql · MySQL 8.x
--
-- Asset Service metadata + business-row reference join.
-- Owned by openspec/changes/add-asset-service-mvp/ (capability: asset-service).
-- See the asset spec for the field-set rationale and signed-URL gating for the
-- policy gates that read these columns at upload/download time.

-- ---------------------------------------------------------------------------
-- sr_asset · Asset metadata. One row per object stored in any backend.
-- ---------------------------------------------------------------------------
CREATE TABLE sr_asset (
    id                 VARCHAR(32)   NOT NULL                                        COMMENT 'Snowflake ID, A-prefix',
    tenant_id          VARCHAR(32)   NOT NULL DEFAULT 'default'                       COMMENT 'Tenant (multitenancy capability)',
    owner_id           VARCHAR(32)   NOT NULL                                         COMMENT 'sr_sys_user.id of the uploader',
    storage_backend    VARCHAR(16)   NOT NULL DEFAULT 'local'                         COMMENT 'local | s3 | aliyun_oss · matches StorageAdapter#kind()',
    bucket             VARCHAR(128)  NOT NULL                                         COMMENT 'Logical bucket; for Local = the root dir name; for S3/OSS = the actual bucket',
    object_key         VARCHAR(512)  NOT NULL                                         COMMENT 'Storage key, e.g. <tenant>/<yyyy>/<MM>/<sha256> for the Local adapter',
    original_name      VARCHAR(255)  NOT NULL                                         COMMENT 'Filename as uploaded by the client',
    mime_type          VARCHAR(128)  NOT NULL                                         COMMENT 'application/pdf, image/png, etc. (UploadPolicy verifies vs whitelist)',
    extension          VARCHAR(16)                                                    COMMENT 'Lowercase extension without dot; null when the original had none',
    size_bytes         BIGINT        NOT NULL                                         COMMENT 'File size in bytes (UploadPolicy enforces max)',
    sha256             VARCHAR(64)   NOT NULL                                         COMMENT 'Lowercase hex sha256 of the bytes',
    visibility         VARCHAR(16)   NOT NULL DEFAULT 'private'                       COMMENT 'private | public · public assets skip the access-policy gate on download',
    biz_type           VARCHAR(64)                                                    COMMENT 'Optional business namespace (user.avatar, ticket.attachment, …)',
    ref_id             VARCHAR(64)                                                    COMMENT 'Optional business row id this asset is attached to',
    status             VARCHAR(16)   NOT NULL DEFAULT 'active'                        COMMENT 'pending | active | archived',
    created_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by         VARCHAR(32),
    updated_by         VARCHAR(32),
    deleted            TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at         TIMESTAMP     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_asset_tenant_objectkey (tenant_id, storage_backend, bucket, object_key),
    KEY idx_asset_owner_tenant (tenant_id, owner_id),
    KEY idx_asset_biz_ref      (biz_type, ref_id),
    KEY idx_asset_sha256       (sha256),
    KEY idx_asset_status       (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Asset metadata';

-- ---------------------------------------------------------------------------
-- sr_asset_ref · Composite-PK join so a business row can reference N assets
-- and the asset module can answer "show me every asset under biz_type=X / ref_id=Y".
-- This table is intentionally minimal: no tenant_id (joined via sr_asset.tenant_id),
-- no soft-delete (deleting the join is a hard delete; the underlying asset
-- gets soft-deleted separately).
-- ---------------------------------------------------------------------------
CREATE TABLE sr_asset_ref (
    asset_id    VARCHAR(32)   NOT NULL,
    biz_type    VARCHAR(64)   NOT NULL,
    ref_id      VARCHAR(64)   NOT NULL,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (asset_id, biz_type, ref_id),
    KEY idx_asset_ref_biz (biz_type, ref_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Business row ↔ asset many-to-many';

-- ===== seed_asset_permissions.sql =====
-- StackRivet · seed_asset_permissions.sql · MySQL 8.x
--
-- Adds button-level permissions for the Asset Service
-- under the existing Assets menu (M000000030 seeded in V004).
-- The asset:asset:list permission is already attached to M000000030 itself.
-- This file adds the create + delete button rows + grants them to the
-- bootstrap super_admin (R000000001).
--
-- Owned by openspec/changes/add-asset-service-mvp/ (capability: asset-service).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000030_C', 'default', 'M000000030', 'button', 'Upload asset', NULL, NULL, 'asset:asset:create', NULL, 1, 0, 'active'),
  ('M000000030_D', 'default', 'M000000030', 'button', 'Delete asset', NULL, NULL, 'asset:asset:delete', NULL, 2, 0, 'active');

-- Grant the new button rows to the bootstrap super_admin role. The
-- NOT IN guard makes this idempotent so re-runs against an environment
-- where the rows already landed don't violate the (role_id, menu_id) PK.
INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id IN ('M000000030_C', 'M000000030_D')
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== generator.sql =====
-- StackRivet · generator.sql · MySQL 8.x
--
-- Code generator metadata.
-- Owned by openspec/changes/add-code-generator-mvp/ (capability: code-generator).
-- Field set per database-erd.md §8. Single-table generation only in 1.0
-- (master_detail / tree reserved in template_type but Pro-only).

-- ---------------------------------------------------------------------------
-- sr_gen_table · one imported physical table configured for generation.
-- ---------------------------------------------------------------------------
CREATE TABLE sr_gen_table (
    id              VARCHAR(32)   NOT NULL                                          COMMENT 'Snowflake ID, G-prefix',
    tenant_id       VARCHAR(32)   NOT NULL DEFAULT 'default'                        COMMENT 'Tenant (multitenancy capability)',
    table_name      VARCHAR(128)  NOT NULL                                          COMMENT 'Physical DB table name',
    table_comment   VARCHAR(512)                                                    COMMENT 'Physical table comment',
    class_name      VARCHAR(128)  NOT NULL                                          COMMENT 'Generated Java class name (PascalCase)',
    module_name     VARCHAR(64)   NOT NULL                                          COMMENT 'Target module name',
    feature_name    VARCHAR(64)   NOT NULL                                          COMMENT 'Feature name used in permission tokens',
    package_name    VARCHAR(256)  NOT NULL                                          COMMENT 'Target Java package',
    template_type   VARCHAR(16)   NOT NULL DEFAULT 'single'                         COMMENT 'single | tree | master_detail (1.0 = single only)',
    author          VARCHAR(64)                                                     COMMENT 'Author stamped into generated file headers',
    status          VARCHAR(16)   NOT NULL DEFAULT 'draft'                          COMMENT 'draft | generated | disabled',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      VARCHAR(32),
    updated_by      VARCHAR(32),
    deleted         TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at      TIMESTAMP     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gen_table_tenant_name (tenant_id, table_name),
    KEY idx_gen_table_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Code generator table config';

-- ---------------------------------------------------------------------------
-- sr_gen_column · per-field generation config for an imported table.
-- ---------------------------------------------------------------------------
CREATE TABLE sr_gen_column (
    id                VARCHAR(32)   NOT NULL                                        COMMENT 'Snowflake ID',
    tenant_id         VARCHAR(32)   NOT NULL DEFAULT 'default'                      COMMENT 'Tenant',
    gen_table_id      VARCHAR(32)   NOT NULL                                        COMMENT 'sr_gen_table.id',
    column_name       VARCHAR(128)  NOT NULL                                        COMMENT 'Physical DB column name',
    column_type       VARCHAR(64)   NOT NULL                                        COMMENT 'Physical DB column type',
    java_type         VARCHAR(64)   NOT NULL                                        COMMENT 'Mapped Java type',
    ts_type           VARCHAR(64)   NOT NULL                                        COMMENT 'Mapped TypeScript type',
    field_name        VARCHAR(128)  NOT NULL                                        COMMENT 'camelCase field name',
    field_label       VARCHAR(128)                                                  COMMENT 'Display label',
    primary_key       TINYINT(1)    NOT NULL DEFAULT 0                              COMMENT 'Part of the primary key',
    nullable          TINYINT(1)    NOT NULL DEFAULT 1                              COMMENT 'Column is nullable',
    list_visible      TINYINT(1)    NOT NULL DEFAULT 1                              COMMENT 'Show in the list view',
    form_visible      TINYINT(1)    NOT NULL DEFAULT 1                              COMMENT 'Show in the create/update form',
    query_enabled     TINYINT(1)    NOT NULL DEFAULT 0                              COMMENT 'Usable as a query condition',
    query_type        VARCHAR(16)   NOT NULL DEFAULT 'eq'                           COMMENT 'eq | like | between | in',
    control_type      VARCHAR(32)                                                   COMMENT 'Form control: input | textarea | number | switch | date | datetime | select | asset',
    dict_code         VARCHAR(64)                                                   COMMENT 'Dict type code when control_type = select',
    validation_rules  VARCHAR(1024)                                                 COMMENT 'Validation rules JSON',
    sort_order        INT           NOT NULL DEFAULT 0                              COMMENT 'Display order',
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by        VARCHAR(32),
    updated_by        VARCHAR(32),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gen_column_table_col (gen_table_id, column_name),
    KEY idx_gen_column_table (gen_table_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Code generator column config';

-- ---------------------------------------------------------------------------
-- sr_gen_file · every file written by an apply, with its content hash so the
-- next preview can detect user modifications.
-- ---------------------------------------------------------------------------
CREATE TABLE sr_gen_file (
    id                VARCHAR(32)   NOT NULL                                        COMMENT 'Snowflake ID',
    tenant_id         VARCHAR(32)   NOT NULL DEFAULT 'default'                      COMMENT 'Tenant',
    gen_table_id      VARCHAR(32)   NOT NULL                                        COMMENT 'sr_gen_table.id',
    file_path         VARCHAR(512)  NOT NULL                                        COMMENT 'Relative path of the generated file',
    file_type         VARCHAR(16)   NOT NULL                                        COMMENT 'backend | frontend | test | migration | manifest | ai_rule',
    content_hash      VARCHAR(64)   NOT NULL                                        COMMENT 'sha256 of the content last written by the generator',
    template_version  VARCHAR(32)   NOT NULL                                        COMMENT 'Template version that produced the file',
    last_generated_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gen_file_table_path (gen_table_id, file_path),
    KEY idx_gen_file_table (gen_table_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Code generator file records';

-- ---------------------------------------------------------------------------
-- sr_gen_history · one row per preview/apply/rollback run.
-- ---------------------------------------------------------------------------
CREATE TABLE sr_gen_history (
    id            VARCHAR(32)   NOT NULL                                            COMMENT 'Snowflake ID',
    tenant_id     VARCHAR(32)   NOT NULL DEFAULT 'default'                          COMMENT 'Tenant',
    gen_table_id  VARCHAR(32)   NOT NULL                                            COMMENT 'sr_gen_table.id',
    action        VARCHAR(16)   NOT NULL                                            COMMENT 'preview | apply | rollback',
    operator_id   VARCHAR(32)                                                       COMMENT 'sr_sys_user.id who ran it',
    file_count    INT           NOT NULL DEFAULT 0                                  COMMENT 'Files touched by the run',
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gen_history_table (gen_table_id),
    KEY idx_gen_history_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Code generator run history';

-- ===== seed_generator_permissions.sql =====
-- StackRivet · seed_generator_permissions.sql · MySQL
-- Button-level permissions for the Code Generator menu (M000000040, seeded in
-- V002 with generator:table:list). Adds the import / config / preview / apply
-- permission tokens that the admin UI and the GeneratorController @PreAuthorize
-- checks gate on minimum-privilege permission tokens.
-- ID scheme: M000000040 + _IM/_CF/_PV/_AP (<= 32 chars).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000040_IM', 'default', 'M000000040', 'button', 'Import table',   NULL, NULL, 'generator:table:import',  NULL, 1, 0, 'active'),
  ('M000000040_CF', 'default', 'M000000040', 'button', 'Configure',      NULL, NULL, 'generator:table:config',  NULL, 2, 0, 'active'),
  ('M000000040_PV', 'default', 'M000000040', 'button', 'Preview',        NULL, NULL, 'generator:table:preview', NULL, 3, 0, 'active'),
  ('M000000040_AP', 'default', 'M000000040', 'button', 'Apply',          NULL, NULL, 'generator:table:apply',   NULL, 4, 0, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
VALUES
  ('R000000001', 'M000000040_IM'),
  ('R000000001', 'M000000040_CF'),
  ('R000000001', 'M000000040_PV'),
  ('R000000001', 'M000000040_AP');

-- ===== demo_ticket_table.sql =====
-- StackRivet · demo_ticket_table.sql · MySQL
-- A demo business table for the code generator e2e (and the seed of the E09
-- ticket demo module). Deliberately a NON-sr_ table so MetadataReader offers it
-- for import. Exercises the type mapper across varchar/text/int/decimal/
-- tinyint(1)/date/datetime + audit columns + tenant_id.

CREATE TABLE biz_ticket (
    id           VARCHAR(32)   NOT NULL                                    COMMENT 'Snowflake ID',
    tenant_id    VARCHAR(32)   NOT NULL DEFAULT 'default'                  COMMENT 'Tenant',
    title        VARCHAR(200)  NOT NULL                                    COMMENT 'Ticket title',
    description  TEXT                                                      COMMENT 'Details',
    priority     INT           NOT NULL DEFAULT 0                          COMMENT 'Priority 0-3',
    amount       DECIMAL(18,2)                                             COMMENT 'Billable amount',
    urgent       TINYINT(1)    NOT NULL DEFAULT 0                          COMMENT 'Urgent flag',
    due_on       DATE                                                      COMMENT 'Due date',
    status       VARCHAR(16)   NOT NULL DEFAULT 'open'                     COMMENT 'open | closed',
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by   VARCHAR(32),
    updated_by   VARCHAR(32),
    deleted      TINYINT(1)    NOT NULL DEFAULT 0,
    deleted_at   TIMESTAMP     NULL,
    PRIMARY KEY (id),
    KEY idx_ticket_status (tenant_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Demo ticket table for code-generator e2e';

-- ===== seed_ticket_demo.sql =====
-- StackRivet · seed_ticket_demo.sql · MySQL
-- E09 ticket demo: menu + permissions for the module generated from biz_ticket
-- (backend in stackrivet-demo/com.stackrivet.demo.ticket, frontend in
-- admin-ui/features/ticket). Mirrors what the generator's permissions.sql emits
-- (MGEN_<MODULE> id scheme). Granted to super_admin.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('MGEN_TICKET',    'default', NULL,          'menu',   'Tickets',        '/demo/tickets', 'features/ticket/TicketList', 'ticket:ticket:list',   'list', 110, 1, 'active'),
  ('MGEN_TICKET_C',  'default', 'MGEN_TICKET', 'button', 'Create Ticket',  NULL,            NULL,                         'ticket:ticket:create', NULL,   1,   0, 'active'),
  ('MGEN_TICKET_U',  'default', 'MGEN_TICKET', 'button', 'Update Ticket',  NULL,            NULL,                         'ticket:ticket:update', NULL,   2,   0, 'active'),
  ('MGEN_TICKET_D',  'default', 'MGEN_TICKET', 'button', 'Delete Ticket',  NULL,            NULL,                         'ticket:ticket:delete', NULL,   3,   0, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu WHERE id LIKE 'MGEN_TICKET%';

-- ===== task_core.sql =====
-- StackRivet · task_core.sql · MySQL 8.x
--
-- Async task state model: idempotent submission, progress,
-- cancellation, retry, timeout, result linkage, and structured error fields.
-- This is intentionally framework-neutral: SnailJob/PowerJob adapters can
-- drive the state machine later without changing the API contract.

CREATE TABLE sr_task_instance (
    id               VARCHAR(32)    NOT NULL                                      COMMENT 'Snowflake ID, K-prefix',
    tenant_id        VARCHAR(32)    NOT NULL DEFAULT 'default'                    COMMENT 'Tenant (Community = default)',
    task_type        VARCHAR(64)    NOT NULL                                      COMMENT 'Business task type, e.g. asset-cleanup',
    title            VARCHAR(128)   NOT NULL                                      COMMENT 'Human-readable task title',
    biz_key          VARCHAR(128)                                                 COMMENT 'Optional business row or aggregate key',
    idempotency_key  VARCHAR(128)                                                 COMMENT 'Optional client/server idempotency key',
    payload          TEXT                                                         COMMENT 'JSON payload snapshot; never stores secrets',
    status           VARCHAR(16)    NOT NULL DEFAULT 'PENDING'                    COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/RETRYING/CANCELLED/TIMEOUT',
    progress         INT            NOT NULL DEFAULT 0                            COMMENT '0..100',
    retry_count      INT            NOT NULL DEFAULT 0                            COMMENT 'Retries already requested',
    max_retries      INT            NOT NULL DEFAULT 0                            COMMENT 'Maximum allowed retries',
    cancel_requested TINYINT(1)     NOT NULL DEFAULT 0                            COMMENT 'Client requested cancellation',
    timeout_at       TIMESTAMP      NULL                                          COMMENT 'Absolute timeout deadline',
    started_at       TIMESTAMP      NULL,
    finished_at      TIMESTAMP      NULL,
    result_asset_id  VARCHAR(32)                                                  COMMENT 'Optional sr_asset.id for generated artifact',
    result_summary   TEXT                                                         COMMENT 'Short result/progress summary',
    error_code       VARCHAR(64)                                                  COMMENT 'Machine-readable error code',
    error_category   VARCHAR(32)                                                  COMMENT 'VALIDATION/PERMISSION/IO/REMOTE/TIMEOUT/UNKNOWN',
    error_message    VARCHAR(1024)                                                COMMENT 'Redacted operator-facing error message',
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by       VARCHAR(32),
    updated_by       VARCHAR(32),
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_tenant_idem (tenant_id, idempotency_key),
    KEY idx_task_tenant_status_updated (tenant_id, status, updated_at),
    KEY idx_task_tenant_type_status (tenant_id, task_type, status),
    KEY idx_task_timeout (status, timeout_at),
    KEY idx_task_biz_key (tenant_id, biz_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Async task instances';

-- ===== seed_task_permissions.sql =====
-- StackRivet · seed_task_permissions.sql · MySQL
-- Button-level permissions for Async Tasks (M000000050 seeded in V002).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_C', 'default', 'M000000050', 'button', 'Submit task', NULL, NULL, 'task:task:create', NULL, 1, 0, 'active'),
  ('M000000050_X', 'default', 'M000000050', 'button', 'Cancel task', NULL, NULL, 'task:task:cancel', NULL, 2, 0, 'active'),
  ('M000000050_R', 'default', 'M000000050', 'button', 'Retry task',  NULL, NULL, 'task:task:retry',  NULL, 3, 0, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id IN ('M000000050_C', 'M000000050_X', 'M000000050_R')
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== seed_task_run_permission.sql =====
-- StackRivet · seed_task_run_permission.sql · MySQL
-- Explicit run permission for the local task execution bridge.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_U', 'default', 'M000000050', 'button', 'Run task', NULL, NULL, 'task:task:run', NULL, 4, 0, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id = 'M000000050_U'
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== rename_param_key.sql =====
-- Rename sr_sys_param.`key` -> param_key (cross-DB dialect fix, fix-postgres-dialect).
--
-- `key` is a reserved word in MySQL, PostgreSQL and ANSI SQL. The entity mapped it
-- with a literal MySQL backtick (`@TableField("`key`")`), which is valid only on
-- MySQL and produced invalid SQL on PostgreSQL (backticks are not identifier quotes
-- in PG). Renaming to the non-reserved `param_key` removes the dialect landmine so a
-- single un-quoted mapping works on both vendors. Existing data and the
-- uk_param_tenant_key unique constraint follow the renamed column automatically.
--
-- MySQL 8.0+ supports RENAME COLUMN (target is MySQL 8.4 LTS / 8.0.x).
ALTER TABLE sr_sys_param RENAME COLUMN `key` TO param_key;

-- ===== regroup_menu_ia.sql =====
-- StackRivet · regroup_menu_ia.sql · MySQL
-- Information-architecture regroup of the seeded sidebar (sr_sys_menu):
--   * New "Platform" dir groups the product's marquee features
--     (Code Generator, Assets, Async Tasks) instead of leaving them as loose
--     top-level singletons.
--   * "System" dir renamed to "Administration" and its children reordered so
--     org entities (Users/Roles/Departments/Posts) precede config
--     (Menus/Dictionaries/Parameters).
--   * New "Examples" dir holds the ticket CRUD demo, so the demo no longer
--     sits as a peer of real product features.
-- Dirs must be granted to the super_admin role (R000000001) the same way the
-- existing System/Audit dirs are, or their re-parented children would orphan.
-- The admin UI hides the Examples section (and the FE-only Design System link)
-- outside dev builds; this migration only governs the data model.

-- 1) New grouping dirs (pure containers: no component / permission).
INSERT INTO sr_sys_menu (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000060', 'default', NULL, 'dir', 'Platform', '/platform', NULL, NULL, 'sliders', 15, 1, 'active'),
  ('M000000070', 'default', NULL, 'dir', 'Examples', '/examples', NULL, NULL, 'list',    70, 1, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
VALUES ('R000000001', 'M000000060'),
       ('R000000001', 'M000000070');

-- 2) Re-parent the platform features under "Platform" (Code Generator leads).
UPDATE sr_sys_menu SET parent_id = 'M000000060', sort_order = 41 WHERE id = 'M000000040'; -- Code Generator
UPDATE sr_sys_menu SET parent_id = 'M000000060', sort_order = 42 WHERE id = 'M000000030'; -- Assets
UPDATE sr_sys_menu SET parent_id = 'M000000060', sort_order = 43 WHERE id = 'M000000050'; -- Async Tasks

-- 3) Rename System -> Administration and reorder its children
--    (Users/Roles/Departments/Posts before Menus/Dictionaries/Parameters).
UPDATE sr_sys_menu SET title = 'Administration' WHERE id = 'M000000010';
UPDATE sr_sys_menu SET sort_order = 14 WHERE id = 'M000000017'; -- Posts
UPDATE sr_sys_menu SET sort_order = 15 WHERE id = 'M000000014'; -- Menus
UPDATE sr_sys_menu SET sort_order = 16 WHERE id = 'M000000015'; -- Dictionaries
UPDATE sr_sys_menu SET sort_order = 17 WHERE id = 'M000000016'; -- Parameters

-- 4) Move the ticket demo under "Examples".
UPDATE sr_sys_menu SET parent_id = 'M000000070', sort_order = 41 WHERE id = 'MGEN_TICKET'; -- Tickets

-- ===== seed_snailjob_summary_permission.sql =====
-- StackRivet · seed_snailjob_summary_permission.sql · MySQL
-- Read-only permission for the optional SnailJob summary. The endpoints only exist
-- when the stackrivet-scheduler-snailjob module + summary are enabled; this seeds the permission
-- into the catalog and grants it to the super-admin role. Button under Async Tasks (M000000050).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_S', 'default', 'M000000050', 'button', 'View SnailJob summary', NULL, NULL, 'scheduler:snailjob:view', NULL, 5, 0, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id = 'M000000050_S'
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');


-- Dashboard overview count indexes (DashboardService).
--
-- Each count is an all-equality, tenant-scoped predicate that would otherwise
-- force a full scan growing with the table:
--   sr_sys_user   WHERE tenant_id = ? AND deleted = false
--   sr_gen_table  WHERE tenant_id = ? AND deleted = false AND status = 'generated'
--   sr_asset      WHERE tenant_id = ? AND deleted = false
-- sr_task_instance (WHERE tenant_id = ?) is already served by the existing
-- idx_task_tenant_status_updated (tenant_id, ...) leftmost prefix, so it is omitted.
CREATE INDEX idx_user_tenant_deleted             ON sr_sys_user  (tenant_id, deleted);
CREATE INDEX idx_gen_table_tenant_deleted_status ON sr_gen_table (tenant_id, deleted, status);
CREATE INDEX idx_asset_tenant_deleted            ON sr_asset     (tenant_id, deleted);

