package com.stackrivet.system.auth;

import com.stackrivet.common.system.AuthUser;
import com.stackrivet.common.system.MenuRow;
import com.stackrivet.common.system.SystemUserDirectory;
import com.stackrivet.common.system.UserProfile;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC implementation of the auth-facing system user directory.
 *
 * <p>Raw JDBC is intentional here, mirroring {@code JdbcDeptScopeResolver}: the
 * login path must resolve the just-authenticated user's own roles and menus
 * without re-entering MyBatis data-scope interception. The schema knowledge
 * stays inside the owning {@code system} module.
 */
@Component
public class JdbcSystemUserDirectory implements SystemUserDirectory {

    private static final String USER_SQL = """
            SELECT id, username, password_hash, status, deleted
              FROM sr_sys_user
             WHERE username = ?
               AND tenant_id = ?
            """;

    // This path is raw JDBC (it bypasses the MyBatis tenant interceptor by design)
    // and joins the junction tables, which carry no tenant_id of their own. Joining
    // sr_sys_user gives the user's own tenant, and r.tenant_id = u.tenant_id AND
    // m.tenant_id = u.tenant_id keep the result to roles and menus in that tenant —
    // the same ownership the SysUser/SysRole services apply when granting.
    private static final String AUTHORITIES_SQL = """
            SELECT DISTINCT m.permission
              FROM sr_sys_user_role ur
              JOIN sr_sys_user      u  ON u.id       = ur.user_id
              JOIN sr_sys_role      r  ON r.id       = ur.role_id
              JOIN sr_sys_role_menu rm ON rm.role_id = ur.role_id
              JOIN sr_sys_menu      m  ON m.id       = rm.menu_id
             WHERE ur.user_id = ?
               AND m.permission IS NOT NULL
               AND m.status = 'active'
               AND r.tenant_id = u.tenant_id
               AND m.tenant_id = u.tenant_id
            """;

    private static final String USER_BY_ID_SQL = """
            SELECT id, username, nickname, email, avatar_asset_id
              FROM sr_sys_user
             WHERE id = ?
            """;

    private static final String USER_TENANT_BY_ID_SQL = """
            SELECT tenant_id
              FROM sr_sys_user
             WHERE id = ?
            """;

    private static final String USER_DEPT_BY_ID_SQL = """
            SELECT dept_id
              FROM sr_sys_user
             WHERE id = ?
            """;

    private static final String ROLE_SCOPES_SQL = """
            SELECT r.data_scope
              FROM sr_sys_user_role ur
              JOIN sr_sys_user      u ON u.id = ur.user_id
              JOIN sr_sys_role      r ON r.id = ur.role_id
             WHERE ur.user_id = ?
               AND r.tenant_id = u.tenant_id
            """;

    private static final String UPDATE_LAST_LOGIN_SQL =
            "UPDATE sr_sys_user SET last_login_at = ? WHERE id = ?";

    private static final String MENUS_FOR_USER_SQL = """
            SELECT DISTINCT m.id, m.parent_id, m.type, m.title, m.path, m.component,
                            m.permission, m.icon, m.sort_order, m.visible
              FROM sr_sys_user_role ur
              JOIN sr_sys_user      u  ON u.id       = ur.user_id
              JOIN sr_sys_role      r  ON r.id       = ur.role_id
              JOIN sr_sys_role_menu rm ON rm.role_id = ur.role_id
              JOIN sr_sys_menu      m  ON m.id       = rm.menu_id
             WHERE ur.user_id = ?
               AND m.status   = 'active'
               AND m.visible  = true
               AND r.tenant_id = u.tenant_id
               AND m.tenant_id = u.tenant_id
             ORDER BY m.sort_order ASC, m.id ASC
            """;

    private final JdbcTemplate jdbc;

    public JdbcSystemUserDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<AuthUser> findAuthUser(String username, String tenantId) {
        try {
            Map<String, Object> row = jdbc.queryForMap(USER_SQL, username, tenantId);
            return Optional.of(new AuthUser(
                    String.valueOf(row.get("id")),
                    String.valueOf(row.get("username")),
                    String.valueOf(row.get("password_hash")),
                    String.valueOf(row.get("status")),
                    toBool(row.get("deleted"))
            ));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    @Override
    public List<String> findPermissions(String userId) {
        return jdbc.queryForList(AUTHORITIES_SQL, String.class, userId);
    }

    @Override
    public Optional<UserProfile> findProfile(String userId) {
        try {
            Map<String, Object> row = jdbc.queryForMap(USER_BY_ID_SQL, userId);
            return Optional.of(new UserProfile(
                    String.valueOf(row.get("id")),
                    String.valueOf(row.get("username")),
                    (String) row.get("nickname"),
                    (String) row.get("email"),
                    (String) row.get("avatar_asset_id")
            ));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    @Override
    public String findTenantId(String userId) {
        try {
            return jdbc.queryForObject(USER_TENANT_BY_ID_SQL, String.class, userId);
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    @Override
    public String findDeptId(String userId) {
        try {
            return jdbc.queryForObject(USER_DEPT_BY_ID_SQL, String.class, userId);
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    @Override
    public List<String> findRoleDataScopeCodes(String userId) {
        return jdbc.queryForList(ROLE_SCOPES_SQL, String.class, userId);
    }

    @Override
    public List<MenuRow> findVisibleMenuRows(String userId) {
        return jdbc.query(MENUS_FOR_USER_SQL, (rs, rowNum) -> new MenuRow(
                rs.getString("id"),
                rs.getString("parent_id"),
                rs.getString("type"),
                rs.getString("title"),
                rs.getString("path"),
                rs.getString("component"),
                rs.getString("permission"),
                rs.getString("icon"),
                rs.getInt("sort_order"),
                toBool(rs.getObject("visible"))
        ), userId);
    }

    @Override
    public void recordLastLogin(String userId, LocalDateTime when) {
        jdbc.update(UPDATE_LAST_LOGIN_SQL, when, userId);
    }

    private static boolean toBool(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        String s = value.toString();
        return "1".equals(s) || "true".equalsIgnoreCase(s);
    }
}
