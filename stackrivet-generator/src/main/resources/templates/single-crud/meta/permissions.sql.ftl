-- Generated permission seed for ${className} (${tableName}) · template single-crud ${templateVersion}.
-- Apply via Flyway (rename to V<next>__${moduleName}_permissions.sql, place in
-- db/migration/common/). Dialect-neutral (MySQL + PostgreSQL): visible uses the
-- TRUE/FALSE boolean keywords (valid on both MySQL TINYINT(1) and PostgreSQL
-- BOOLEAN); status is a string. Do NOT use 1/0 integer literals — they fail to
-- insert into the PostgreSQL BOOLEAN column.
-- Review the menu id prefix (MGEN_${moduleName?upper_case}) for collisions before applying.

INSERT INTO sr_sys_menu
  (id, tenant_id, parent_id, type, title, path, component, permission, icon, sort_order, visible, status)
VALUES
  ('MGEN_${moduleName?upper_case}',   'default', NULL,                          'menu',   '${tableComment}',      '/${resourceName}', 'features/${moduleName}/${className}List', '${permissionPrefix}:list',   'list', 100, TRUE, 'active'),
  ('MGEN_${moduleName?upper_case}_C', 'default', 'MGEN_${moduleName?upper_case}', 'button', 'Create ${className}',  NULL,               NULL,                                      '${permissionPrefix}:create', NULL,   1,   FALSE, 'active'),
  ('MGEN_${moduleName?upper_case}_U', 'default', 'MGEN_${moduleName?upper_case}', 'button', 'Update ${className}',  NULL,               NULL,                                      '${permissionPrefix}:update', NULL,   2,   FALSE, 'active'),
  ('MGEN_${moduleName?upper_case}_D', 'default', 'MGEN_${moduleName?upper_case}', 'button', 'Delete ${className}',  NULL,               NULL,                                      '${permissionPrefix}:delete', NULL,   3,   FALSE, 'active');

-- Grant the whole menu subtree to super_admin.
INSERT INTO sr_sys_role_menu (role_id, menu_id)
SELECT 'R000000001', id FROM sr_sys_menu WHERE id LIKE 'MGEN_${moduleName?upper_case}%';
