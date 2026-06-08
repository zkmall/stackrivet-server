package com.stackrivet.task.instance.controller;

import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.task.execution.TaskExecutionService;
import com.stackrivet.task.instance.dto.TaskQueryRequest;
import com.stackrivet.task.instance.dto.TaskRetryRequest;
import com.stackrivet.task.instance.dto.TaskSubmitRequest;
import com.stackrivet.task.instance.service.TaskInstanceService;
import com.stackrivet.task.instance.vo.TaskInstanceResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Async task instance API · {@code /api/v1/tasks}.
 */
@Tag(name = "Task Instances")
@RestController
@RequestMapping("/api/v1/tasks")
public class TaskInstanceController {

    private final TaskInstanceService taskService;
    private final TaskExecutionService executionService;

    public TaskInstanceController(TaskInstanceService taskService, TaskExecutionService executionService) {
        this.taskService = taskService;
        this.executionService = executionService;
    }

    @Operation(summary = "List task instances")
    @GetMapping
    @PreAuthorize("hasAuthority('task:task:list')")
    public R<PageR<TaskInstanceResponse>> list(@ModelAttribute TaskQueryRequest query) {
        var page = taskService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), TaskInstanceResponse::from));
    }

    @Operation(summary = "Get task instance detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('task:task:list')")
    public R<TaskInstanceResponse> get(@PathVariable String id) {
        return R.ok(TaskInstanceResponse.from(taskService.getById(id)));
    }

    @Operation(summary = "Submit a task instance")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('task:task:create')")
    public R<TaskInstanceResponse> submit(@Valid @RequestBody TaskSubmitRequest request) {
        return R.ok(TaskInstanceResponse.from(taskService.submit(request)));
    }

    @Operation(summary = "Run a pending or retrying task")
    @PostMapping("/{id}/run")
    @PreAuthorize("hasAuthority('task:task:run')")
    public R<TaskInstanceResponse> run(@PathVariable String id) {
        var task = executionService.enqueue(id, TenantContext.required());
        return R.ok(TaskInstanceResponse.from(task));
    }

    @Operation(summary = "Cancel a pending/running/retrying task")
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('task:task:cancel')")
    public R<TaskInstanceResponse> cancel(@PathVariable String id) {
        return R.ok(TaskInstanceResponse.from(taskService.requestCancel(id)));
    }

    @Operation(summary = "Retry a failed or timed-out task")
    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAuthority('task:task:retry')")
    public R<TaskInstanceResponse> retry(@PathVariable String id,
                                         @Valid @RequestBody(required = false) TaskRetryRequest request) {
        return R.ok(TaskInstanceResponse.from(taskService.retry(id, request)));
    }
}
