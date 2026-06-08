package com.stackrivet.system.menu.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Thin accessor for the {@code sr_sys_role_menu} count used by the menu
 * delete guard ({@code SYSTEM_MENU_HAS_GRANTS_409}). The write side of the
 * junction lives in {@code SysRoleMenuMapper} owned by the role module.
 */
@Mapper
public interface SysMenuGrantMapper {

    @Select("SELECT COUNT(*) FROM sr_sys_role_menu WHERE menu_id = #{menuId}")
    long countGrantsByMenu(@Param("menuId") String menuId);
}
