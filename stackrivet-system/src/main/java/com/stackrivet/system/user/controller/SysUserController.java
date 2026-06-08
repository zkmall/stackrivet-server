package com.stackrivet.system.user.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.user.dto.UserCreateRequest;
import com.stackrivet.system.user.dto.UserQueryRequest;
import com.stackrivet.system.user.dto.UserResetPasswordRequest;
import com.stackrivet.system.user.dto.UserUpdateRequest;
import com.stackrivet.system.user.service.SysUserService;
import com.stackrivet.system.user.vo.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/v1/users")
public class SysUserController {

    private final SysUserService userService;

    public SysUserController(SysUserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "List users (paginated, with data permission)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:user:list')")
    public R<PageR<UserResponse>> list(@ModelAttribute UserQueryRequest query) {
        // Grants batch-loaded in the service (one IN-query) — no per-row N+1,
        // and the controller never touches entity types (ArchUnit).
        return R.ok(userService.pageResponses(query));
    }

    @Operation(summary = "Get user detail (includes role grants)")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:list') or hasAuthority('system:user:view')")
    public R<UserResponse> get(@PathVariable String id) {
        return R.ok(UserResponse.from(userService.getById(id), userService::getRoleIds));
    }

    @Operation(summary = "Create a user (with optional role grants)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:user:create')")
    public R<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
        return R.ok(UserResponse.from(userService.create(request), userService::getRoleIds));
    }

    @Operation(summary = "Update a user (PATCH-style; roleIds replace atomically)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:update')")
    public R<UserResponse> update(@PathVariable String id, @Valid @RequestBody UserUpdateRequest request) {
        return R.ok(UserResponse.from(userService.update(id, request), userService::getRoleIds));
    }

    @Operation(summary = "Soft-delete a user (clears role grants first)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:delete')")
    public R<Void> delete(@PathVariable String id) {
        userService.softDelete(id);
        return R.ok();
    }

    @Operation(summary = "Reset a user's password")
    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('system:user:reset-password')")
    public R<Void> resetPassword(@PathVariable String id, @Valid @RequestBody UserResetPasswordRequest request) {
        userService.resetPassword(id, request.newPassword());
        return R.ok();
    }
}
