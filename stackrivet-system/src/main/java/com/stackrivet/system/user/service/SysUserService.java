package com.stackrivet.system.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.user.dto.UserCreateRequest;
import com.stackrivet.system.user.dto.UserQueryRequest;
import com.stackrivet.system.user.dto.UserUpdateRequest;
import com.stackrivet.common.web.PageR;
import com.stackrivet.system.user.entity.SysUserEntity;
import com.stackrivet.system.user.vo.UserResponse;

import java.util.List;

public interface SysUserService {

    Page<SysUserEntity> page(UserQueryRequest query);

    /** Paged users mapped to the API view, with role grants batch-loaded (no per-row N+1). */
    PageR<UserResponse> pageResponses(UserQueryRequest query);

    SysUserEntity getById(String id);

    /** Current role grants for the user (rows in {@code sr_sys_user_role}). */
    List<String> getRoleIds(String userId);

    SysUserEntity create(UserCreateRequest request);

    SysUserEntity update(String id, UserUpdateRequest request);

    void softDelete(String id);

    void resetPassword(String id, String newRawPassword);
}
