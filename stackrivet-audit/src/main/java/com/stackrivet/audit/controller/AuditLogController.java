package com.stackrivet.audit.controller;

import com.stackrivet.audit.dto.ExceptionLogQueryRequest;
import com.stackrivet.audit.dto.LoginLogQueryRequest;
import com.stackrivet.audit.dto.OperationLogQueryRequest;
import com.stackrivet.audit.service.ExceptionLogService;
import com.stackrivet.audit.service.LoginLogService;
import com.stackrivet.audit.service.OperationLogService;
import com.stackrivet.audit.vo.ExceptionLogResponse;
import com.stackrivet.audit.vo.LoginLogResponse;
import com.stackrivet.audit.vo.OperationLogResponse;
import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Audit log read-only query surface · {@code /api/v1/audit}.
 * <p>
 * Three list endpoints, three permission tokens (minimum-privilege):
 * <ul>
 *   <li>{@code GET /operations} · {@code audit:operation:list}</li>
 *   <li>{@code GET /logins}     · {@code audit:login:list}</li>
 *   <li>{@code GET /exceptions} · {@code audit:exception:list}</li>
 * </ul>
 * <p>
 * No write endpoints — audit logs are append-only via the three internal
 * triggers (operation AOP / login event listener / exception SPI hook).
 *
 */
@Tag(name = "Audit Logs")
@RestController
@RequestMapping("/api/v1/audit")
public class AuditLogController {

    private final OperationLogService operationLogService;
    private final LoginLogService loginLogService;
    private final ExceptionLogService exceptionLogService;

    public AuditLogController(OperationLogService operationLogService,
                              LoginLogService loginLogService,
                              ExceptionLogService exceptionLogService) {
        this.operationLogService = operationLogService;
        this.loginLogService = loginLogService;
        this.exceptionLogService = exceptionLogService;
    }

    @Operation(summary = "List operation logs (paginated)")
    @GetMapping("/operations")
    @PreAuthorize("hasAuthority('audit:operation:list')")
    public R<PageR<OperationLogResponse>> listOperations(@ModelAttribute OperationLogQueryRequest query) {
        var page = operationLogService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), OperationLogResponse::from));
    }

    @Operation(summary = "List login attempts (paginated)")
    @GetMapping("/logins")
    @PreAuthorize("hasAuthority('audit:login:list')")
    public R<PageR<LoginLogResponse>> listLogins(@ModelAttribute LoginLogQueryRequest query) {
        var page = loginLogService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), LoginLogResponse::from));
    }

    @Operation(summary = "List exception logs (paginated)")
    @GetMapping("/exceptions")
    @PreAuthorize("hasAuthority('audit:exception:list')")
    public R<PageR<ExceptionLogResponse>> listExceptions(@ModelAttribute ExceptionLogQueryRequest query) {
        var page = exceptionLogService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), ExceptionLogResponse::from));
    }
}
