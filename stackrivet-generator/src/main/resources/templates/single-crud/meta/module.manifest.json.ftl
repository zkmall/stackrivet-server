{
  "module": "${moduleName}",
  "version": "1.0.0",
  "templateVersion": "${templateVersion}",
  "table": "${tableName}",
  "className": "${className}",
  "resource": "/api/v1/${resourceName}",
  "menus": [
    { "title": "${tableComment}", "path": "/${resourceName}", "permission": "${permissionPrefix}:list" }
  ],
  "permissions": [
    "${permissionPrefix}:list",
    "${permissionPrefix}:create",
    "${permissionPrefix}:update",
    "${permissionPrefix}:delete"
  ],
  "migrations": [
    "${moduleName}__permissions.sql"
  ],
  "aiRules": "docs/ai/modules/${moduleName}.md"
}
