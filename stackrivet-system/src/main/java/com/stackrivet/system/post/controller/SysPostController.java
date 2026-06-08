package com.stackrivet.system.post.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.system.post.dto.PostCreateRequest;
import com.stackrivet.system.post.dto.PostQueryRequest;
import com.stackrivet.system.post.dto.PostUpdateRequest;
import com.stackrivet.system.post.service.SysPostService;
import com.stackrivet.system.post.vo.PostResponse;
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
 * Post (job title) management · {@code /api/v1/posts}.
 * Permission tokens: {@code system:post:{list,create,update,delete}}.
 */
@Tag(name = "Posts")
@RestController
@RequestMapping("/api/v1/posts")
public class SysPostController {

    private final SysPostService postService;

    public SysPostController(SysPostService postService) {
        this.postService = postService;
    }

    @Operation(summary = "List posts (paginated)")
    @GetMapping
    @PreAuthorize("hasAuthority('system:post:list')")
    public R<PageR<PostResponse>> list(@ModelAttribute PostQueryRequest query) {
        var page = postService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), PostResponse::from));
    }

    @Operation(summary = "Get post detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:post:list')")
    public R<PostResponse> get(@PathVariable String id) {
        return R.ok(PostResponse.from(postService.getById(id)));
    }

    @Operation(summary = "Create a post")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('system:post:create')")
    public R<PostResponse> create(@Valid @RequestBody PostCreateRequest request) {
        return R.ok(PostResponse.from(postService.create(request)));
    }

    @Operation(summary = "Update a post (code immutable)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:post:update')")
    public R<PostResponse> update(@PathVariable String id,
                                  @Valid @RequestBody PostUpdateRequest request) {
        return R.ok(PostResponse.from(postService.update(id, request)));
    }

    @Operation(summary = "Delete a post")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:post:delete')")
    public R<Void> delete(@PathVariable String id) {
        postService.delete(id);
        return R.ok();
    }
}
