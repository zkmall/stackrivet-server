package com.stackrivet.system.role.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.role.dto.RoleCreateRequest;
import com.stackrivet.system.role.dto.RoleQueryRequest;
import com.stackrivet.system.role.dto.RoleUpdateRequest;
import com.stackrivet.system.role.service.SysRoleService;
import com.stackrivet.system.role.vo.RoleResponse;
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

/**
 * Role management · {@code /api/v1/roles}.
 * Permission tokens: {@code system:role:{list,create,update,delete}}.
 */
@Tag(name = "Roles")
@RestController
@RequestMapping("/api/v1/roles")
public class SysRoleController {

    private final SysRoleService roleService;

    public SysRoleController(SysRoleService roleService) {
        this.roleService = roleService;
    }

    @Operation(summary = "List roles (paginated)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:role:list')")
    public R<PageR<RoleResponse>> list(@ModelAttribute RoleQueryRequest query) {
        // Grants are batch-loaded in the service (one IN-query) — no per-row N+1,
        // and the controller never touches entity types (ArchUnit).
        return R.ok(roleService.pageResponses(query));
    }

    @Operation(summary = "Get role detail (includes menu grants)")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:list')")
    public R<RoleResponse> get(@PathVariable String id) {
        return R.ok(RoleResponse.from(roleService.getById(id), roleService::getMenuIds));
    }

    @Operation(summary = "Create a role (with optional menu grants)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:role:create')")
    public R<RoleResponse> create(@Valid @RequestBody RoleCreateRequest request) {
        return R.ok(RoleResponse.from(roleService.create(request), roleService::getMenuIds));
    }

    @Operation(summary = "Update a role (code immutable; menuIds replace atomically)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:update')")
    public R<RoleResponse> update(@PathVariable String id,
                                  @Valid @RequestBody RoleUpdateRequest request) {
        return R.ok(RoleResponse.from(roleService.update(id, request), roleService::getMenuIds));
    }

    @Operation(summary = "Delete a role (refuses if users still assigned)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:delete')")
    public R<Void> delete(@PathVariable String id) {
        roleService.delete(id);
        return R.ok();
    }
}
