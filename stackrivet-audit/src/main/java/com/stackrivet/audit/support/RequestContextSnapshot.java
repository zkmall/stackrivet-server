package com.stackrivet.audit.support;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Tiny helper for the three trigger paths (AOP, login listener, exception SPI)
 * to pull the current request's IP and User-Agent without each path duplicating
 * the {@code RequestContextHolder} dance. All accessors are null-safe — outside
 * a request scope (e.g. async event listener fired off-thread), they return null.
 */
public final class RequestContextSnapshot {

    private RequestContextSnapshot() {}

    public static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    /** Best-effort client IP. Prefers {@code X-Forwarded-For} when present. */
    public static String clientIp(HttpServletRequest request) {
        if (request == null) return null;
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        return request.getRemoteAddr();
    }

    public static String userAgent(HttpServletRequest request) {
        return request == null ? null : request.getHeader("User-Agent");
    }

    public static String path(HttpServletRequest request) {
        return request == null ? null : request.getRequestURI();
    }
}
