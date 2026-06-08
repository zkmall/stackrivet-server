package com.stackrivet.system.user.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Junction-table accessor for {@code sr_sys_user_role}. Reads + writes are
 * orchestrated by {@code SysUserServiceImpl} inside {@code @Transactional}
 * so the atomic replace (physical delete of the user's grants followed by
 * re-insert) is guaranteed. The junction table itself has no soft-delete column.
 */
@Mapper
public interface SysUserRoleMapper {

    @Insert("INSERT INTO sr_sys_user_role(user_id, role_id) VALUES (#{userId}, #{roleId})")
    int insertGrant(@Param("userId") String userId, @Param("roleId") String roleId);

    @Delete("DELETE FROM sr_sys_user_role WHERE user_id = #{userId}")
    int deleteGrantsByUser(@Param("userId") String userId);

    @Select("SELECT role_id FROM sr_sys_user_role WHERE user_id = #{userId}")
    List<String> selectRoleIds(@Param("userId") String userId);

    /**
     * Batch grant lookup for a page of users — one {@code IN (...)} query instead of
     * one {@code selectRoleIds} per row (eliminates the list-endpoint N+1). Each row is
     * {@code {user_id, role_id}}; the service groups them into a {@code user_id -> [role_id]}
     * map. {@code user_id}/{@code role_id} are lowercase on both MySQL and PostgreSQL.
     */
    @Select("""
            <script>
            SELECT user_id, role_id FROM sr_sys_user_role
            WHERE user_id IN
            <foreach item="id" collection="userIds" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Map<String, Object>> selectGrantsByUserIds(@Param("userIds") Collection<String> userIds);
}
