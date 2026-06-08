package com.stackrivet.system.role.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.role.dto.RoleCreateRequest;
import com.stackrivet.system.role.dto.RoleQueryRequest;
import com.stackrivet.system.role.dto.RoleUpdateRequest;
import com.stackrivet.common.web.PageR;
import com.stackrivet.system.role.entity.SysRoleEntity;
import com.stackrivet.system.role.vo.RoleResponse;

import java.util.List;

public interface SysRoleService {

    Page<SysRoleEntity> page(RoleQueryRequest query);

    /** Paged roles mapped to the API view, with menu grants batch-loaded (no per-row N+1). */
    PageR<RoleResponse> pageResponses(RoleQueryRequest query);

    SysRoleEntity getById(String id);

    List<String> getMenuIds(String roleId);

    SysRoleEntity create(RoleCreateRequest request);

    SysRoleEntity update(String id, RoleUpdateRequest request);

    void delete(String id);
}
