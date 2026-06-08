package com.stackrivet.system.menu.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.menu.dto.MenuCreateRequest;
import com.stackrivet.system.menu.dto.MenuQueryRequest;
import com.stackrivet.system.menu.dto.MenuUpdateRequest;
import com.stackrivet.system.menu.service.SysMenuService;
import com.stackrivet.system.menu.vo.MenuResponse;
import com.stackrivet.system.menu.vo.MenuTreeNode;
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

import java.util.List;

/**
 * Menu / button / API permission management · {@code /api/v1/menus}.
 * Permission tokens: {@code system:menu:{list,create,update,delete}}.
 */
@Tag(name = "Menus")
@RestController
@RequestMapping("/api/v1/menus")
public class SysMenuController {

    private final SysMenuService menuService;

    public SysMenuController(SysMenuService menuService) {
        this.menuService = menuService;
    }

    @Operation(summary = "List menus (paginated, flat)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:menu:list')")
    public R<PageR<MenuResponse>> list(@ModelAttribute MenuQueryRequest query) {
        var page = menuService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), MenuResponse::from));
    }

    @Operation(summary = "Get menu tree (recursive)")
    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('system:menu:list')")
    public R<List<MenuTreeNode>> tree() {
        return R.ok(menuService.tree());
    }

    @Operation(summary = "Get menu detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:menu:list')")
    public R<MenuResponse> get(@PathVariable String id) {
        return R.ok(MenuResponse.from(menuService.getById(id)));
    }

    @Operation(summary = "Create a menu / button / api row")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:menu:create')")
    public R<MenuResponse> create(@Valid @RequestBody MenuCreateRequest request) {
        return R.ok(MenuResponse.from(menuService.create(request)));
    }

    @Operation(summary = "Update a menu (PATCH-style merge; cycle-guarded)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:menu:update')")
    public R<MenuResponse> update(@PathVariable String id,
                                  @Valid @RequestBody MenuUpdateRequest request) {
        return R.ok(MenuResponse.from(menuService.update(id, request)));
    }

    @Operation(summary = "Delete a menu (refuses if has children or role grants)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:menu:delete')")
    public R<Void> delete(@PathVariable String id) {
        menuService.delete(id);
        return R.ok();
    }
}
