package com.stackrivet.common.system;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * System-owned identity data required by the security module.
 *
 * <p>The interface lives in {@code common} so {@code security} can consume the
 * contract without depending on the {@code system} module and creating a module
 * cycle. The JDBC implementation belongs to {@code system}, which owns the
 * {@code sr_sys_*} schema.
 */
public interface SystemUserDirectory {

    Optional<AuthUser> findAuthUser(String username, String tenantId);

    List<String> findPermissions(String userId);

    Optional<UserProfile> findProfile(String userId);

    String findTenantId(String userId);

    String findDeptId(String userId);

    List<String> findRoleDataScopeCodes(String userId);

    List<MenuRow> findVisibleMenuRows(String userId);

    void recordLastLogin(String userId, LocalDateTime when);
}
