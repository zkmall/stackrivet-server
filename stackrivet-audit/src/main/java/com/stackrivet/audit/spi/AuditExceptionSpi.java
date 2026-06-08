package com.stackrivet.audit.spi;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Public SPI for higher-level modules (chiefly {@code stackrivet-app}'s
 * {@code GlobalExceptionHandler}) to feed exceptions into the audit pipeline
 * without taking a hard dependency on {@code ExceptionLogService} or any audit
 * entity type.
 * <p>
 * The app injects this as {@code Optional<AuditExceptionSpi>} so the app boots
 * cleanly if the audit module is excluded from the classpath. When the audit
 * module is present, the active implementation writes a row to
 * {@code sr_audit_exception_log}; when absent, the no-op fallback skips silently.
 */
public interface AuditExceptionSpi {

    /**
     * Record an uncaught or 5xx exception.
     *
     * @param ex      the throwable as the global handler received it; never null
     * @param request the current request (for path + user-id context); may be null
     */
    void recordException(Throwable ex, HttpServletRequest request);
}
