package com.stackrivet.audit.spi.impl;

import com.stackrivet.audit.entity.ExceptionLogEntity;
import com.stackrivet.audit.service.ExceptionLogService;
import com.stackrivet.audit.spi.AuditExceptionSpi;
import com.stackrivet.audit.support.PrincipalIdResolver;
import com.stackrivet.audit.support.RequestContextSnapshot;
import com.stackrivet.audit.support.SensitiveDataRedactor;
import com.stackrivet.common.web.TraceIdHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Active SPI implementation — wires the {@code GlobalExceptionHandler} → audit
 * pipeline. Composed of three concerns: identify the trace + path + user,
 * capture a digested stack, and hand off to {@code ExceptionLogService}.
 * <p>
 * Failures inside this path are swallowed; a broken audit must never break the
 * request that surfaced the original exception.
 */
@Component
public class AuditExceptionSpiImpl implements AuditExceptionSpi {

    private static final int STACK_DIGEST_LIMIT = 2048;

    private final ExceptionLogService exceptionLogService;

    public AuditExceptionSpiImpl(ExceptionLogService exceptionLogService) {
        this.exceptionLogService = exceptionLogService;
    }

    @Override
    public void recordException(Throwable ex, HttpServletRequest request) {
        if (ex == null) return;
        try {
            HttpServletRequest req = request != null ? request : RequestContextSnapshot.currentRequest();
            ExceptionLogEntity e = new ExceptionLogEntity();
            e.setTraceId(TraceIdHolder.current());
            e.setExceptionType(ex.getClass().getName());
            e.setMessage(SensitiveDataRedactor.redact(ex.getMessage()));
            e.setStackDigest(captureStackDigest(ex));
            e.setPath(RequestContextSnapshot.path(req));
            e.setUserId(PrincipalIdResolver.userId(PrincipalIdResolver.currentAuthentication()));
            exceptionLogService.record(e);
        } catch (Throwable swallow) {
            // Audit must never throw out of the global handler.
        }
    }

    private static String captureStackDigest(Throwable ex) {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            ex.printStackTrace(pw);
        }
        // Redact before truncating: a stack trace can embed secrets via a nested
        // cause message (e.g. a SQLException echoing a bound parameter, or a
        // validation message quoting the offending value). Redaction runs on the
        // full text first so a secret near the 2 KB boundary cannot slip through.
        return SensitiveDataRedactor.redact(sw.toString(), STACK_DIGEST_LIMIT);
    }
}
