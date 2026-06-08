package com.stackrivet.system.param.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.param.dto.ParamCreateRequest;
import com.stackrivet.system.param.dto.ParamQueryRequest;
import com.stackrivet.system.param.dto.ParamUpdateRequest;
import com.stackrivet.system.param.service.SysParamService;
import com.stackrivet.system.param.vo.SysParamResponse;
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
 * System parameter management API · {@code /api/v1/params}.
 * <p>
 * Permission tokens (minimum-privilege):
 * <ul>
 *   <li>{@code system:param:list}   — required for any {@code GET}.</li>
 *   <li>{@code system:param:create} — required for {@code POST}.</li>
 *   <li>{@code system:param:update} — required for {@code PUT}.</li>
 *   <li>{@code system:param:delete} — required for {@code DELETE}.</li>
 * </ul>
 * (Parameter configuration).
 */
@Tag(name = "Parameters")
@RestController
@RequestMapping("/api/v1/params")
public class SysParamController {

    private final SysParamService paramService;

    public SysParamController(SysParamService paramService) {
        this.paramService = paramService;
    }

    @Operation(summary = "List parameters (paginated, with optional filters)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:param:list')")
    public R<PageR<SysParamResponse>> list(@ModelAttribute ParamQueryRequest query) {
        var page = paramService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), SysParamResponse::from));
    }

    @Operation(summary = "Get parameter detail (value redacted if encrypted)")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:param:list')")
    public R<SysParamResponse> get(@PathVariable String id) {
        return R.ok(SysParamResponse.from(paramService.getById(id)));
    }

    @Operation(summary = "Create a parameter")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:param:create')")
    public R<SysParamResponse> create(@Valid @RequestBody ParamCreateRequest request) {
        return R.ok(SysParamResponse.from(paramService.create(request)));
    }

    @Operation(summary = "Update a parameter (key immutable)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:param:update')")
    public R<SysParamResponse> update(@PathVariable String id,
                                      @Valid @RequestBody ParamUpdateRequest request) {
        return R.ok(SysParamResponse.from(paramService.update(id, request)));
    }

    @Operation(summary = "Delete a parameter")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:param:delete')")
    public R<Void> delete(@PathVariable String id) {
        paramService.delete(id);
        return R.ok();
    }
}
