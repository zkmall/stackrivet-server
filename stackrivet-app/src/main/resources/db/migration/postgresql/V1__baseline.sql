-- StackRivet · V1__baseline.sql · PostgreSQL
-- Consolidated baseline — the single authoritative schema for a fresh install.
-- A fresh database applies just this one file; later changes ship as new versioned migrations.

-- ===== system_base.sql =====
-- StackRivet · system_base.sql · PostgreSQL 16+
--
-- Mirror of the MySQL system_base migration. Same 11 tables, same field set,
-- PostgreSQL dialect: BOOLEAN instead of TINYINT(1); plain TIMESTAMP (Spring
-- application layer updates updated_at since PG has no native ON UPDATE);
-- "key" must be quoted because it is a reserved-ish identifier. No ENGINE/COLLATE.

-- sr_sys_user
CREATE TABLE sr_sys_user (
    id              VARCHAR(32)   NOT NULL,
    tenant_id       VARCHAR(32)   NOT NULL DEFAULT 'default',
    username        VARCHAR(64)   NOT NULL,
    password_hash   VARCHAR(255)  NOT NULL,
    nickname        VARCHAR(64)   NOT NULL,
    email           VARCHAR(128),
    mobile          VARCHAR(32),
    avatar_asset_id VARCHAR(32),
    dept_id         VARCHAR(32),
    status          VARCHAR(16)   NOT NULL DEFAULT 'active',
    last_login_at   TIMESTAMP     NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(32),
    updated_by      VARCHAR(32),
    deleted         BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_tenant_username UNIQUE (tenant_id, username)
);
CREATE INDEX idx_user_dept   ON sr_sys_user (dept_id);
CREATE INDEX idx_user_status ON sr_sys_user (status);

-- sr_sys_dept
CREATE TABLE sr_sys_dept (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    parent_id   VARCHAR(32),
    name        VARCHAR(128)  NOT NULL,
    code        VARCHAR(64),
    sort_order  INTEGER       NOT NULL DEFAULT 0,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_dept_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_dept_parent ON sr_sys_dept (parent_id);

-- sr_sys_post
CREATE TABLE sr_sys_post (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    sort_order  INTEGER       NOT NULL DEFAULT 0,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_post_tenant_code UNIQUE (tenant_id, code)
);

-- sr_sys_role
CREATE TABLE sr_sys_role (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    data_scope  VARCHAR(16)   NOT NULL DEFAULT 'self',
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(32),
    updated_by  VARCHAR(32),
    deleted     BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_role_tenant_code UNIQUE (tenant_id, code)
);

-- sr_sys_menu
CREATE TABLE sr_sys_menu (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    parent_id   VARCHAR(32),
    type        VARCHAR(16)   NOT NULL,
    title       VARCHAR(128)  NOT NULL,
    path        VARCHAR(255),
    component   VARCHAR(255),
    permission  VARCHAR(128),
    icon        VARCHAR(64),
    sort_order  INTEGER       NOT NULL DEFAULT 0,
    visible     BOOLEAN       NOT NULL DEFAULT TRUE,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_menu_permission UNIQUE (tenant_id, permission)
);
CREATE INDEX idx_menu_parent ON sr_sys_menu (parent_id);

-- Junction tables
CREATE TABLE sr_sys_user_role (
    user_id    VARCHAR(32) NOT NULL,
    role_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id)
);
CREATE INDEX idx_user_role_role ON sr_sys_user_role (role_id);

CREATE TABLE sr_sys_role_menu (
    role_id    VARCHAR(32) NOT NULL,
    menu_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id, menu_id)
);
CREATE INDEX idx_role_menu_menu ON sr_sys_role_menu (menu_id);

CREATE TABLE sr_sys_user_post (
    user_id    VARCHAR(32) NOT NULL,
    post_id    VARCHAR(32) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, post_id)
);
CREATE INDEX idx_user_post_post ON sr_sys_user_post (post_id);

-- Dictionaries
CREATE TABLE sr_sys_dict_type (
    id          VARCHAR(32)   NOT NULL,
    tenant_id   VARCHAR(32)   NOT NULL DEFAULT 'default',
    code        VARCHAR(64)   NOT NULL,
    name        VARCHAR(128)  NOT NULL,
    status      VARCHAR(16)   NOT NULL DEFAULT 'active',
    remark      VARCHAR(255),
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dict_type_tenant_code UNIQUE (tenant_id, code)
);

CREATE TABLE sr_sys_dict_item (
    id            VARCHAR(32)   NOT NULL,
    dict_type_id  VARCHAR(32)   NOT NULL,
    label         VARCHAR(128)  NOT NULL,
    value         VARCHAR(128)  NOT NULL,
    color         VARCHAR(32),
    sort_order    INTEGER       NOT NULL DEFAULT 0,
    status        VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_dict_item_type ON sr_sys_dict_item (dict_type_id);

-- Parameters ("key" is a reserved word in many SQL dialects; quote it)
CREATE TABLE sr_sys_param (
    id           VARCHAR(32)   NOT NULL,
    tenant_id    VARCHAR(32)   NOT NULL DEFAULT 'default',
    "key"        VARCHAR(128)  NOT NULL,
    value        TEXT,
    value_type   VARCHAR(16)   NOT NULL DEFAULT 'string',
    scope        VARCHAR(16)   NOT NULL DEFAULT 'system',
    encrypted    BOOLEAN       NOT NULL DEFAULT FALSE,
    remark       VARCHAR(255),
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_param_tenant_key UNIQUE (tenant_id, "key")
);

-- ===== seed_admin.sql =====
-- StackRivet · seed_admin.sql · PostgreSQL
-- Mirror of the MySQL seed; same data, with PostgreSQL-friendly boolean literals
-- (true/false instead of 1/0). No reserved-word columns are inserted here, so
-- this file is structurally identical to the MySQL one.

INSERT INTO sr_sys_role (id, tenant_id, code, name, data_scope, status, created_by)
VALUES
  ('R000000001', 'default', 'super_admin', 'Super Administrator', 'all',  'active', 'system'),
  ('R000000002', 'default', 'user',        'Standard User',       'self', 'active', 'system');

INSERT INTO sr_sys_user (id, tenant_id, username, password_hash, nickname, email, status, created_by)
VALUES
  ('U000000001', 'default', 'admin',
   '$2a$10$yXLvM/thI8PkbQp5aodYg.xMRhK05.FYdVjnMlMGHRwOOUCcCmrAC',
   'Administrator', 'admin@stackrivet.local', 'active', 'system');

INSERT INTO sr_sys_user_role (user_id, role_id) VALUES ('U000000001', 'R000000001');

INSERT INTO sr_sys_menu (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000001', 'default', NULL,        'dir',  'Dashboard',         '/dashboard',         'features/dashboard/DashboardView', NULL,                       'dashboard', 10, TRUE, 'active'),
  ('M000000010', 'default', NULL,        'dir',  'System',            '/system',            NULL,                                NULL,                       'settings',  20, TRUE, 'active'),
  ('M000000011', 'default', 'M000000010','menu', 'Users',             '/system/users',      'features/system/users/UserList',    'system:user:list',         'users',     11, TRUE, 'active'),
  ('M000000012', 'default', 'M000000010','menu', 'Roles',             '/system/roles',      'features/system/roles/RoleList',    'system:role:list',         'shield',    12, TRUE, 'active'),
  ('M000000013', 'default', 'M000000010','menu', 'Departments',       '/system/depts',      'features/system/depts/DeptTree',    'system:dept:list',         'folder',    13, TRUE, 'active'),
  ('M000000014', 'default', 'M000000010','menu', 'Menus',             '/system/menus',      'features/system/menus/MenuTree',    'system:menu:list',         'list',      14, TRUE, 'active'),
  ('M000000015', 'default', 'M000000010','menu', 'Dictionaries',      '/system/dicts',      'features/system/dicts/DictList',    'system:dict:list',         'book',      15, TRUE, 'active'),
  ('M000000016', 'default', 'M000000010','menu', 'Parameters',        '/system/params',     'features/system/params/ParamList',  'system:param:list',        'sliders',   16, TRUE, 'active'),
  ('M000000020', 'default', NULL,        'dir',  'Audit',             '/audit',             NULL,                                NULL,                       'shield',    30, TRUE, 'active'),
  ('M000000021', 'default', 'M000000020','menu', 'Operation Logs',    '/audit/operations',  'features/audit/OperationLogList',   'audit:operation:list',     'list',      21, TRUE, 'active'),
  ('M000000022', 'default', 'M000000020','menu', 'Login Logs',        '/audit/logins',      'features/audit/LoginLogList',       'audit:login:list',         'log-in',    22, TRUE, 'active'),
  ('M000000023', 'default', 'M000000020','menu', 'Exception Logs',    '/audit/exceptions',  'features/audit/ExceptionLogList',   'audit:exception:list',     'alert',     23, TRUE, 'active'),
  ('M000000030', 'default', NULL,        'menu', 'Assets',             '/assets',            'features/asset/AssetList',          'asset:asset:list',         'image',     40, TRUE, 'active'),
  ('M000000040', 'default', NULL,        'menu', 'Code Generator',     '/generator',         'features/generator/GeneratorHome',  'generator:table:list',     'code',      50, TRUE, 'active'),
  ('M000000050', 'default', NULL,        'menu', 'Async Tasks',        '/tasks',             'features/task/TaskList',            'task:task:list',           'clock',     60, TRUE, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu;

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
-- StackRivet · audit_tables.sql · PostgreSQL
-- Creates the three audit log tables defined in database-erd.md §6.1 / §6.2 / §6.3.
-- Cross-DB twin of the mysql variant. No backticks, no TINYINT, no ENGINE / COLLATE clauses.
-- Boolean columns use real BOOLEAN. Timestamps default to CURRENT_TIMESTAMP.

CREATE TABLE sr_audit_operation_log (
    id               VARCHAR(32)   NOT NULL,
    trace_id         VARCHAR(64),
    user_id          VARCHAR(32),
    username         VARCHAR(64),
    ip               VARCHAR(64),
    user_agent       VARCHAR(512),
    method           VARCHAR(8)    NOT NULL,
    path             VARCHAR(512)  NOT NULL,
    operation        VARCHAR(255),
    operation_type   VARCHAR(32),
    request_summary  VARCHAR(512),
    response_summary VARCHAR(512),
    success          BOOLEAN       NOT NULL DEFAULT TRUE,
    error_message    VARCHAR(255),
    duration_ms      INTEGER       NOT NULL DEFAULT 0,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_audit_op_created ON sr_audit_operation_log (created_at);
CREATE INDEX idx_audit_op_user    ON sr_audit_operation_log (user_id);
CREATE INDEX idx_audit_op_trace   ON sr_audit_operation_log (trace_id);

CREATE TABLE sr_audit_login_log (
    id              VARCHAR(32)   NOT NULL,
    trace_id        VARCHAR(64),
    username        VARCHAR(64)   NOT NULL,
    user_id         VARCHAR(32),
    ip              VARCHAR(64),
    user_agent      VARCHAR(512),
    success         BOOLEAN       NOT NULL,
    failure_reason  VARCHAR(255),
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_audit_login_created  ON sr_audit_login_log (created_at);
CREATE INDEX idx_audit_login_user     ON sr_audit_login_log (user_id);
CREATE INDEX idx_audit_login_username ON sr_audit_login_log (username);
CREATE INDEX idx_audit_login_success  ON sr_audit_login_log (success);

CREATE TABLE sr_audit_exception_log (
    id              VARCHAR(32)   NOT NULL,
    trace_id        VARCHAR(64),
    exception_type  VARCHAR(255)  NOT NULL,
    message         VARCHAR(512),
    stack_digest    VARCHAR(2048),
    path            VARCHAR(512),
    user_id         VARCHAR(32),
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_audit_exc_created ON sr_audit_exception_log (created_at);
CREATE INDEX idx_audit_exc_trace   ON sr_audit_exception_log (trace_id);
CREATE INDEX idx_audit_exc_type    ON sr_audit_exception_log (exception_type);

-- ===== seed_post_menu.sql =====
-- StackRivet · seed_post_menu.sql · PostgreSQL
-- Twin of the mysql variant. Same semantics, no dialect quirks.

INSERT INTO sr_sys_menu (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000017', 'default', 'M000000010', 'menu',
   'Posts', '/system/posts',
   'features/system/posts/PostList',
   'system:post:list',
   'briefcase', 17, true, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
VALUES ('R000000001', 'M000000017');

-- ===== seed_button_permissions.sql =====
-- StackRivet · seed_button_permissions.sql · PostgreSQL
-- Cross-DB twin of the mysql variant. Same semantics, no dialect quirks.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  -- System / Users
  ('M000000011_C', 'default', 'M000000011', 'button', 'Create user',  NULL, NULL, 'system:user:create',  NULL, 1, false, 'active'),
  ('M000000011_U', 'default', 'M000000011', 'button', 'Update user',  NULL, NULL, 'system:user:update',  NULL, 2, false, 'active'),
  ('M000000011_D', 'default', 'M000000011', 'button', 'Delete user',  NULL, NULL, 'system:user:delete',  NULL, 3, false, 'active'),
  -- System / Roles
  ('M000000012_C', 'default', 'M000000012', 'button', 'Create role',  NULL, NULL, 'system:role:create',  NULL, 1, false, 'active'),
  ('M000000012_U', 'default', 'M000000012', 'button', 'Update role',  NULL, NULL, 'system:role:update',  NULL, 2, false, 'active'),
  ('M000000012_D', 'default', 'M000000012', 'button', 'Delete role',  NULL, NULL, 'system:role:delete',  NULL, 3, false, 'active'),
  -- System / Departments
  ('M000000013_C', 'default', 'M000000013', 'button', 'Create dept',  NULL, NULL, 'system:dept:create',  NULL, 1, false, 'active'),
  ('M000000013_U', 'default', 'M000000013', 'button', 'Update dept',  NULL, NULL, 'system:dept:update',  NULL, 2, false, 'active'),
  ('M000000013_D', 'default', 'M000000013', 'button', 'Delete dept',  NULL, NULL, 'system:dept:delete',  NULL, 3, false, 'active'),
  -- System / Menus
  ('M000000014_C', 'default', 'M000000014', 'button', 'Create menu',  NULL, NULL, 'system:menu:create',  NULL, 1, false, 'active'),
  ('M000000014_U', 'default', 'M000000014', 'button', 'Update menu',  NULL, NULL, 'system:menu:update',  NULL, 2, false, 'active'),
  ('M000000014_D', 'default', 'M000000014', 'button', 'Delete menu',  NULL, NULL, 'system:menu:delete',  NULL, 3, false, 'active'),
  -- System / Dictionaries
  ('M000000015_C', 'default', 'M000000015', 'button', 'Create dict',  NULL, NULL, 'system:dict:create',  NULL, 1, false, 'active'),
  ('M000000015_U', 'default', 'M000000015', 'button', 'Update dict',  NULL, NULL, 'system:dict:update',  NULL, 2, false, 'active'),
  ('M000000015_D', 'default', 'M000000015', 'button', 'Delete dict',  NULL, NULL, 'system:dict:delete',  NULL, 3, false, 'active'),
  -- System / Parameters
  ('M000000016_C', 'default', 'M000000016', 'button', 'Create param', NULL, NULL, 'system:param:create', NULL, 1, false, 'active'),
  ('M000000016_U', 'default', 'M000000016', 'button', 'Update param', NULL, NULL, 'system:param:update', NULL, 2, false, 'active'),
  ('M000000016_D', 'default', 'M000000016', 'button', 'Delete param', NULL, NULL, 'system:param:delete', NULL, 3, false, 'active'),
  -- System / Posts
  ('M000000017_C', 'default', 'M000000017', 'button', 'Create post',  NULL, NULL, 'system:post:create',  NULL, 1, false, 'active'),
  ('M000000017_U', 'default', 'M000000017', 'button', 'Update post',  NULL, NULL, 'system:post:update',  NULL, 2, false, 'active'),
  ('M000000017_D', 'default', 'M000000017', 'button', 'Delete post',  NULL, NULL, 'system:post:delete',  NULL, 3, false, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE type = 'button' AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== seed_sample_data.sql =====
-- StackRivet · PostgreSQL · sample data so the admin shell
-- isn't empty on first boot. Idempotent via ON CONFLICT (id) DO NOTHING.
-- Mirrors the MySQL variant; only the conflict syntax differs.

-- ---------------------------------------------------------------------------
-- Departments
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_dept (id, tenant_id, parent_id, name, code, sort_order, status, created_by)
VALUES
  ('X000000001', 'default', NULL,         'StackRivet HQ', 'HQ',       10, 'active', 'system'),
  ('X000000010', 'default', 'X000000001', 'Engineering',   'ENG',      20, 'active', 'system'),
  ('X000000011', 'default', 'X000000010', 'Backend',       'ENG-BE',   21, 'active', 'system'),
  ('X000000012', 'default', 'X000000010', 'Frontend',      'ENG-FE',   22, 'active', 'system'),
  ('X000000020', 'default', 'X000000001', 'Sales',         'SALES',    30, 'active', 'system')
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Posts
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_post (id, tenant_id, code, name, sort_order, status, created_by)
VALUES
  ('J000000001', 'default', 'CEO',         'Chief Executive Officer',  10, 'active', 'system'),
  ('J000000002', 'default', 'CTO',         'Chief Technology Officer', 20, 'active', 'system'),
  ('J000000003', 'default', 'ENG_MGR',     'Engineering Manager',      30, 'active', 'system'),
  ('J000000004', 'default', 'BACKEND_DEV', 'Backend Engineer',         40, 'active', 'system'),
  ('J000000005', 'default', 'SALES_REP',   'Sales Representative',     50, 'active', 'system')
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Parameters (PostgreSQL doesn't need backticks around 'key').
-- ---------------------------------------------------------------------------
INSERT INTO sr_sys_param (id, tenant_id, "key", value, value_type, scope, encrypted, remark)
VALUES
  ('P000000001', 'default', 'system.brand',           'StackRivet',                    'string',  'system', FALSE, 'Product brand displayed in admin shell'),
  ('P000000002', 'default', 'system.version',         '0.1.0-M1',                      'string',  'system', FALSE, 'Current release tag'),
  ('P000000003', 'default', 'system.maintenance',     'false',                         'boolean', 'system', FALSE, 'Toggle to put the platform into read-only banner mode'),
  ('P000000004', 'default', 'system.uploadMaxMb',     '20',                            'number',  'system', FALSE, 'Max single-file upload size in megabytes (asset module)'),
  ('P000000005', 'default', 'integrations.smtp.pass', 'changeme-rotate-before-prod',   'string',  'system', TRUE,  'SMTP credential · masked in API responses')
ON CONFLICT (id) DO NOTHING;

-- ===== asset.sql =====
-- StackRivet · asset.sql · PostgreSQL 16+
--
-- Mirror of the MySQL asset migration. Same field set, PG dialect:
-- BOOLEAN in place of TINYINT(1); plain TIMESTAMP (Spring + MP fill updated_at
-- since PG has no native ON UPDATE); no ENGINE / CHARSET.
-- See the asset spec for the field rationale.

CREATE TABLE sr_asset (
    id                 VARCHAR(32)   NOT NULL,
    tenant_id          VARCHAR(32)   NOT NULL DEFAULT 'default',
    owner_id           VARCHAR(32)   NOT NULL,
    storage_backend    VARCHAR(16)   NOT NULL DEFAULT 'local',
    bucket             VARCHAR(128)  NOT NULL,
    object_key         VARCHAR(512)  NOT NULL,
    original_name      VARCHAR(255)  NOT NULL,
    mime_type          VARCHAR(128)  NOT NULL,
    extension          VARCHAR(16),
    size_bytes         BIGINT        NOT NULL CHECK (size_bytes >= 0),
    sha256             VARCHAR(64)   NOT NULL,
    visibility         VARCHAR(16)   NOT NULL DEFAULT 'private',
    biz_type           VARCHAR(64),
    ref_id             VARCHAR(64),
    status             VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by         VARCHAR(32),
    updated_by         VARCHAR(32),
    deleted            BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at         TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_asset_tenant_objectkey UNIQUE (tenant_id, storage_backend, bucket, object_key)
);
CREATE INDEX idx_asset_owner_tenant ON sr_asset (tenant_id, owner_id);
CREATE INDEX idx_asset_biz_ref      ON sr_asset (biz_type, ref_id);
CREATE INDEX idx_asset_sha256       ON sr_asset (sha256);
CREATE INDEX idx_asset_status       ON sr_asset (status);

CREATE TABLE sr_asset_ref (
    asset_id    VARCHAR(32)   NOT NULL,
    biz_type    VARCHAR(64)   NOT NULL,
    ref_id      VARCHAR(64)   NOT NULL,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (asset_id, biz_type, ref_id)
);
CREATE INDEX idx_asset_ref_biz ON sr_asset_ref (biz_type, ref_id);

-- ===== seed_asset_permissions.sql =====
-- StackRivet · seed_asset_permissions.sql · PostgreSQL 16+
-- Cross-DB twin of the mysql variant. Same semantics, no dialect quirks.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000030_C', 'default', 'M000000030', 'button', 'Upload asset', NULL, NULL, 'asset:asset:create', NULL, 1, false, 'active'),
  ('M000000030_D', 'default', 'M000000030', 'button', 'Delete asset', NULL, NULL, 'asset:asset:delete', NULL, 2, false, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id IN ('M000000030_C', 'M000000030_D')
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== generator.sql =====
-- StackRivet · generator.sql · PostgreSQL 16+
--
-- Mirror of the MySQL generator migration. Same field set, PG dialect:
-- BOOLEAN in place of TINYINT(1); plain TIMESTAMP (Spring + MP fill updated_at,
-- PG has no native ON UPDATE); no ENGINE / CHARSET.
-- Field set per database-erd.md §8. capability: code-generator.

CREATE TABLE sr_gen_table (
    id              VARCHAR(32)   NOT NULL,
    tenant_id       VARCHAR(32)   NOT NULL DEFAULT 'default',
    table_name      VARCHAR(128)  NOT NULL,
    table_comment   VARCHAR(512),
    class_name      VARCHAR(128)  NOT NULL,
    module_name     VARCHAR(64)   NOT NULL,
    feature_name    VARCHAR(64)   NOT NULL,
    package_name    VARCHAR(256)  NOT NULL,
    template_type   VARCHAR(16)   NOT NULL DEFAULT 'single',
    author          VARCHAR(64),
    status          VARCHAR(16)   NOT NULL DEFAULT 'draft',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(32),
    updated_by      VARCHAR(32),
    deleted         BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_gen_table_tenant_name UNIQUE (tenant_id, table_name)
);
CREATE INDEX idx_gen_table_status ON sr_gen_table (status);

CREATE TABLE sr_gen_column (
    id                VARCHAR(32)   NOT NULL,
    tenant_id         VARCHAR(32)   NOT NULL DEFAULT 'default',
    gen_table_id      VARCHAR(32)   NOT NULL,
    column_name       VARCHAR(128)  NOT NULL,
    column_type       VARCHAR(64)   NOT NULL,
    java_type         VARCHAR(64)   NOT NULL,
    ts_type           VARCHAR(64)   NOT NULL,
    field_name        VARCHAR(128)  NOT NULL,
    field_label       VARCHAR(128),
    primary_key       BOOLEAN       NOT NULL DEFAULT FALSE,
    nullable          BOOLEAN       NOT NULL DEFAULT TRUE,
    list_visible      BOOLEAN       NOT NULL DEFAULT TRUE,
    form_visible      BOOLEAN       NOT NULL DEFAULT TRUE,
    query_enabled     BOOLEAN       NOT NULL DEFAULT FALSE,
    query_type        VARCHAR(16)   NOT NULL DEFAULT 'eq',
    control_type      VARCHAR(32),
    dict_code         VARCHAR(64),
    validation_rules  VARCHAR(1024),
    sort_order        INT           NOT NULL DEFAULT 0,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by        VARCHAR(32),
    updated_by        VARCHAR(32),
    PRIMARY KEY (id),
    CONSTRAINT uk_gen_column_table_col UNIQUE (gen_table_id, column_name)
);
CREATE INDEX idx_gen_column_table ON sr_gen_column (gen_table_id);

CREATE TABLE sr_gen_file (
    id                VARCHAR(32)   NOT NULL,
    tenant_id         VARCHAR(32)   NOT NULL DEFAULT 'default',
    gen_table_id      VARCHAR(32)   NOT NULL,
    file_path         VARCHAR(512)  NOT NULL,
    file_type         VARCHAR(16)   NOT NULL,
    content_hash      VARCHAR(64)   NOT NULL,
    template_version  VARCHAR(32)   NOT NULL,
    last_generated_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_gen_file_table_path UNIQUE (gen_table_id, file_path)
);
CREATE INDEX idx_gen_file_table ON sr_gen_file (gen_table_id);

CREATE TABLE sr_gen_history (
    id            VARCHAR(32)   NOT NULL,
    tenant_id     VARCHAR(32)   NOT NULL DEFAULT 'default',
    gen_table_id  VARCHAR(32)   NOT NULL,
    action        VARCHAR(16)   NOT NULL,
    operator_id   VARCHAR(32),
    file_count    INT           NOT NULL DEFAULT 0,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_gen_history_table ON sr_gen_history (gen_table_id);
CREATE INDEX idx_gen_history_action ON sr_gen_history (action);

-- ===== seed_generator_permissions.sql =====
-- StackRivet · seed_generator_permissions.sql · PostgreSQL
-- Mirror of the MySQL generator button permissions (same rows, same id scheme).
-- Button-level tokens for M000000040 (Code Generator): import/config/preview/apply.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000040_IM', 'default', 'M000000040', 'button', 'Import table',   NULL, NULL, 'generator:table:import',  NULL, 1, false, 'active'),
  ('M000000040_CF', 'default', 'M000000040', 'button', 'Configure',      NULL, NULL, 'generator:table:config',  NULL, 2, false, 'active'),
  ('M000000040_PV', 'default', 'M000000040', 'button', 'Preview',        NULL, NULL, 'generator:table:preview', NULL, 3, false, 'active'),
  ('M000000040_AP', 'default', 'M000000040', 'button', 'Apply',          NULL, NULL, 'generator:table:apply',   NULL, 4, false, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
VALUES
  ('R000000001', 'M000000040_IM'),
  ('R000000001', 'M000000040_CF'),
  ('R000000001', 'M000000040_PV'),
  ('R000000001', 'M000000040_AP');

-- ===== demo_ticket_table.sql =====
-- StackRivet · demo_ticket_table.sql · PostgreSQL
-- Mirror of the MySQL demo ticket table (code-generator e2e + E09 seed).
-- BOOLEAN in place of TINYINT(1); plain TIMESTAMP; no ENGINE/CHARSET.

CREATE TABLE biz_ticket (
    id           VARCHAR(32)   NOT NULL,
    tenant_id    VARCHAR(32)   NOT NULL DEFAULT 'default',
    title        VARCHAR(200)  NOT NULL,
    description  TEXT,
    priority     INT           NOT NULL DEFAULT 0,
    amount       DECIMAL(18,2),
    urgent       BOOLEAN       NOT NULL DEFAULT FALSE,
    due_on       DATE,
    status       VARCHAR(16)   NOT NULL DEFAULT 'open',
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(32),
    updated_by   VARCHAR(32),
    deleted      BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at   TIMESTAMP     NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_ticket_status ON biz_ticket (tenant_id, status);

-- ===== seed_ticket_demo.sql =====
-- StackRivet · seed_ticket_demo.sql · PostgreSQL
-- Mirror of the MySQL ticket-demo seed (E09). Same rows; visible uses BOOLEAN
-- literals true/false (sr_sys_menu.visible is BOOLEAN on PostgreSQL, TINYINT(1)
-- on MySQL), status is a string.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('MGEN_TICKET',    'default', NULL,          'menu',   'Tickets',        '/demo/tickets', 'features/ticket/TicketList', 'ticket:ticket:list',   'list', 110, true, 'active'),
  ('MGEN_TICKET_C',  'default', 'MGEN_TICKET', 'button', 'Create Ticket',  NULL,            NULL,                         'ticket:ticket:create', NULL,   1, false, 'active'),
  ('MGEN_TICKET_U',  'default', 'MGEN_TICKET', 'button', 'Update Ticket',  NULL,            NULL,                         'ticket:ticket:update', NULL,   2, false, 'active'),
  ('MGEN_TICKET_D',  'default', 'MGEN_TICKET', 'button', 'Delete Ticket',  NULL,            NULL,                         'ticket:ticket:delete', NULL,   3, false, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu WHERE id LIKE 'MGEN_TICKET%';

-- ===== task_core.sql =====
-- StackRivet · task_core.sql · PostgreSQL 16+
--
-- Mirror of the MySQL async task core migration. Boolean columns use real
-- BOOLEAN; updated_at is maintained by the application/MyBatis-Plus fill.

CREATE TABLE sr_task_instance (
    id               VARCHAR(32)    NOT NULL,
    tenant_id        VARCHAR(32)    NOT NULL DEFAULT 'default',
    task_type        VARCHAR(64)    NOT NULL,
    title            VARCHAR(128)   NOT NULL,
    biz_key          VARCHAR(128),
    idempotency_key  VARCHAR(128),
    payload          TEXT,
    status           VARCHAR(16)    NOT NULL DEFAULT 'PENDING',
    progress         INTEGER        NOT NULL DEFAULT 0 CHECK (progress >= 0 AND progress <= 100),
    retry_count      INTEGER        NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    max_retries      INTEGER        NOT NULL DEFAULT 0 CHECK (max_retries >= 0),
    cancel_requested BOOLEAN        NOT NULL DEFAULT FALSE,
    timeout_at       TIMESTAMP      NULL,
    started_at       TIMESTAMP      NULL,
    finished_at      TIMESTAMP      NULL,
    result_asset_id  VARCHAR(32),
    result_summary   TEXT,
    error_code       VARCHAR(64),
    error_category   VARCHAR(32),
    error_message    VARCHAR(1024),
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(32),
    updated_by       VARCHAR(32),
    PRIMARY KEY (id),
    CONSTRAINT uk_task_tenant_idem UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX idx_task_tenant_status_updated ON sr_task_instance (tenant_id, status, updated_at);
CREATE INDEX idx_task_tenant_type_status ON sr_task_instance (tenant_id, task_type, status);
CREATE INDEX idx_task_timeout ON sr_task_instance (status, timeout_at);
CREATE INDEX idx_task_biz_key ON sr_task_instance (tenant_id, biz_key);

-- ===== seed_task_permissions.sql =====
-- StackRivet · seed_task_permissions.sql · PostgreSQL
-- Button-level permissions for Async Tasks (M000000050 seeded in V002).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_C', 'default', 'M000000050', 'button', 'Submit task', NULL, NULL, 'task:task:create', NULL, 1, false, 'active'),
  ('M000000050_X', 'default', 'M000000050', 'button', 'Cancel task', NULL, NULL, 'task:task:cancel', NULL, 2, false, 'active'),
  ('M000000050_R', 'default', 'M000000050', 'button', 'Retry task',  NULL, NULL, 'task:task:retry',  NULL, 3, false, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id IN ('M000000050_C', 'M000000050_X', 'M000000050_R')
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== seed_task_run_permission.sql =====
-- StackRivet · seed_task_run_permission.sql · PostgreSQL
-- Explicit run permission for the local task execution bridge.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_U', 'default', 'M000000050', 'button', 'Run task', NULL, NULL, 'task:task:run', NULL, 4, FALSE, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id = 'M000000050_U'
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');

-- ===== rename_param_key.sql =====
-- Rename sr_sys_param."key" -> param_key (cross-DB dialect fix, fix-postgres-dialect).
-- See the mysql variant for rationale: `key` is a reserved word; the entity's literal
-- MySQL backtick quoting broke on PostgreSQL. Renaming to the non-reserved param_key
-- lets a single un-quoted @TableField mapping work on both vendors. Data and the
-- uk_param_tenant_key unique constraint follow the renamed column automatically.
ALTER TABLE sr_sys_param RENAME COLUMN "key" TO param_key;

-- ===== regroup_menu_ia.sql =====
-- StackRivet · regroup_menu_ia.sql · PostgreSQL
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
  ('M000000060', 'default', NULL, 'dir', 'Platform', '/platform', NULL, NULL, 'sliders', 15, true, 'active'),
  ('M000000070', 'default', NULL, 'dir', 'Examples', '/examples', NULL, NULL, 'list',    70, true, 'active');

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
-- StackRivet · seed_snailjob_summary_permission.sql · PostgreSQL
-- Read-only permission for the optional SnailJob summary. The endpoints only exist
-- when the stackrivet-scheduler-snailjob module + summary are enabled; this seeds the permission
-- into the catalog and grants it to the super-admin role. Button under Async Tasks (M000000050).

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('M000000050_S', 'default', 'M000000050', 'button', 'View SnailJob summary', NULL, NULL, 'scheduler:snailjob:view', NULL, 5, FALSE, 'active');

INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu
WHERE id = 'M000000050_S'
  AND id NOT IN (SELECT menu_id FROM sr_sys_role_menu WHERE role_id = 'R000000001');


-- Dashboard overview count indexes (DashboardService).
--
-- Each count is an all-equality, tenant-scoped predicate that would otherwise
-- force a sequential scan growing with the table:
--   sr_sys_user   WHERE tenant_id = ? AND deleted = false
--   sr_gen_table  WHERE tenant_id = ? AND deleted = false AND status = 'generated'
--   sr_asset      WHERE tenant_id = ? AND deleted = false
-- sr_task_instance (WHERE tenant_id = ?) is already served by the existing
-- idx_task_tenant_status_updated (tenant_id, ...) leftmost prefix, so it is omitted.
CREATE INDEX idx_user_tenant_deleted             ON sr_sys_user  (tenant_id, deleted);
CREATE INDEX idx_gen_table_tenant_deleted_status ON sr_gen_table (tenant_id, deleted, status);
CREATE INDEX idx_asset_tenant_deleted            ON sr_asset     (tenant_id, deleted);

