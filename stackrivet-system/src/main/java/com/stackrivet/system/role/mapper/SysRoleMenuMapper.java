package com.stackrivet.system.role.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Junction-table accessor for {@code sr_sys_role_menu} plus the {@code sr_sys_user_role}
 * count used by the role-delete guard. Kept thin on purpose — bulk insert/replace flows
 * are orchestrated inside {@code SysRoleServiceImpl} with explicit {@code @Transactional}.
 */
@Mapper
public interface SysRoleMenuMapper {

    @Insert("INSERT INTO sr_sys_role_menu(role_id, menu_id) VALUES (#{roleId}, #{menuId})")
    int insertGrant(@Param("roleId") String roleId, @Param("menuId") String menuId);

    @Delete("DELETE FROM sr_sys_role_menu WHERE role_id = #{roleId}")
    int deleteGrantsByRole(@Param("roleId") String roleId);

    @Select("SELECT menu_id FROM sr_sys_role_menu WHERE role_id = #{roleId}")
    List<String> selectMenuIds(@Param("roleId") String roleId);

    /**
     * Batch grant lookup for a page of roles — one {@code IN (...)} query instead of
     * one {@code selectMenuIds} per row (eliminates the list-endpoint N+1). Each row is
     * {@code {role_id, menu_id}}; the service groups them into a {@code role_id -> [menu_id]}
     * map. {@code role_id}/{@code menu_id} are lowercase on both MySQL and PostgreSQL.
     */
    @Select("""
            <script>
            SELECT role_id, menu_id FROM sr_sys_role_menu
            WHERE role_id IN
            <foreach item="id" collection="roleIds" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Map<String, Object>> selectGrantsByRoleIds(@Param("roleIds") Collection<String> roleIds);

    @Select("SELECT COUNT(*) FROM sr_sys_user_role WHERE role_id = #{roleId}")
    long countUsersByRole(@Param("roleId") String roleId);
}
