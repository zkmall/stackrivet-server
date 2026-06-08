package com.stackrivet.system.dept.controller;

import com.stackrivet.common.web.R;
import com.stackrivet.system.dept.dto.DeptCreateRequest;
import com.stackrivet.system.dept.dto.DeptUpdateRequest;
import com.stackrivet.system.dept.service.SysDeptService;
import com.stackrivet.system.dept.vo.DeptResponse;
import com.stackrivet.system.dept.vo.DeptTreeNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Department tree management · {@code /api/v1/departments}.
 * <p>
 * Permission tokens (minimum-privilege): {@code system:dept:{list,create,update,delete}}.
 *
 */
@Tag(name = "Departments")
@RestController
@RequestMapping("/api/v1/departments")
public class SysDeptController {

    private final SysDeptService deptService;

    public SysDeptController(SysDeptService deptService) {
        this.deptService = deptService;
    }

    @Operation(summary = "Department tree (single-call full forest)")
    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('system:dept:list')")
    public R<List<DeptTreeNode>> tree() {
        return R.ok(deptService.tree());
    }

    @Operation(summary = "Get department detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dept:list')")
    public R<DeptResponse> get(@PathVariable String id) {
        return R.ok(DeptResponse.from(deptService.getById(id)));
    }

    @Operation(summary = "Create a department")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:dept:create')")
    public R<DeptResponse> create(@Valid @RequestBody DeptCreateRequest request) {
        return R.ok(DeptResponse.from(deptService.create(request)));
    }

    @Operation(summary = "Update a department (cycle-checked on re-parent)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dept:update')")
    public R<DeptResponse> update(@PathVariable String id,
                                  @Valid @RequestBody DeptUpdateRequest request) {
        return R.ok(DeptResponse.from(deptService.update(id, request)));
    }

    @Operation(summary = "Delete a department (refused if children remain)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dept:delete')")
    public R<Void> delete(@PathVariable String id) {
        deptService.delete(id);
        return R.ok();
    }
}
