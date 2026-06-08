package com.stackrivet.system.dict.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.dict.dto.DictItemCreateRequest;
import com.stackrivet.system.dict.dto.DictItemQueryRequest;
import com.stackrivet.system.dict.dto.DictItemUpdateRequest;
import com.stackrivet.system.dict.dto.DictTypeCreateRequest;
import com.stackrivet.system.dict.dto.DictTypeQueryRequest;
import com.stackrivet.system.dict.dto.DictTypeUpdateRequest;
import com.stackrivet.system.dict.service.SysDictItemService;
import com.stackrivet.system.dict.service.SysDictTypeService;
import com.stackrivet.system.dict.vo.DictItemResponse;
import com.stackrivet.system.dict.vo.DictTypeResponse;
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
 * Dictionary management API · {@code /api/v1/dictionaries}.
 * <p>
 * Permission tokens (minimum-privilege):
 * <ul>
 *   <li>{@code system:dict:list}   — required for any {@code GET}.</li>
 *   <li>{@code system:dict:create} — required for {@code POST}.</li>
 *   <li>{@code system:dict:update} — required for {@code PUT}.</li>
 *   <li>{@code system:dict:delete} — required for {@code DELETE}.</li>
 * </ul>
 * (Dictionary management).
 */
@Tag(name = "Dictionaries")
@RestController
@RequestMapping("/api/v1/dictionaries")
public class SysDictController {

    private final SysDictTypeService typeService;
    private final SysDictItemService itemService;

    public SysDictController(SysDictTypeService typeService, SysDictItemService itemService) {
        this.typeService = typeService;
        this.itemService = itemService;
    }

    // ---------------------------------------------------------------- types

    @Operation(summary = "List dictionary types (paginated)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:dict:list')")
    public R<PageR<DictTypeResponse>> listTypes(@ModelAttribute DictTypeQueryRequest query) {
        var page = typeService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), DictTypeResponse::from));
    }

    @Operation(summary = "Get dictionary type detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public R<DictTypeResponse> getType(@PathVariable String id) {
        return R.ok(DictTypeResponse.from(typeService.getById(id)));
    }

    @Operation(summary = "Create a dictionary type")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:dict:create')")
    public R<DictTypeResponse> createType(@Valid @RequestBody DictTypeCreateRequest request) {
        return R.ok(DictTypeResponse.from(typeService.create(request)));
    }

    @Operation(summary = "Update a dictionary type")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dict:update')")
    public R<DictTypeResponse> updateType(@PathVariable String id,
                                          @Valid @RequestBody DictTypeUpdateRequest request) {
        return R.ok(DictTypeResponse.from(typeService.update(id, request)));
    }

    @Operation(summary = "Delete a dictionary type (refuses if any items remain)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    public R<Void> deleteType(@PathVariable String id) {
        typeService.delete(id);
        return R.ok();
    }

    // ---------------------------------------------------------------- items

    @Operation(summary = "List items of a dictionary type (paginated, sorted)")
    @GetMapping("/{typeId}/items")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public R<PageR<DictItemResponse>> listItems(@PathVariable String typeId,
                                                @ModelAttribute DictItemQueryRequest query) {
        var page = itemService.page(typeId, query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), DictItemResponse::from));
    }

    @Operation(summary = "Create a dictionary item under a type")
    @PostMapping("/{typeId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:dict:create')")
    public R<DictItemResponse> createItem(@PathVariable String typeId,
                                          @Valid @RequestBody DictItemCreateRequest request) {
        return R.ok(DictItemResponse.from(itemService.create(typeId, request)));
    }

    @Operation(summary = "Update a dictionary item")
    @PutMapping("/items/{id}")
    @PreAuthorize("hasAuthority('system:dict:update')")
    public R<DictItemResponse> updateItem(@PathVariable String id,
                                          @Valid @RequestBody DictItemUpdateRequest request) {
        return R.ok(DictItemResponse.from(itemService.update(id, request)));
    }

    @Operation(summary = "Delete a dictionary item")
    @DeleteMapping("/items/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    public R<Void> deleteItem(@PathVariable String id) {
        itemService.delete(id);
        return R.ok();
    }
}
