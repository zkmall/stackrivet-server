package com.stackrivet.common.web;

/**
 * Per-request trace identifier. Populated by a servlet filter or async wrapper
 * and exposed to log MDC and the {@link R} response wrapper.
 */
public final class TraceIdHolder {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TraceIdHolder() {}

    public static String current() {
        return CURRENT.get();
    }

    public static void set(String traceId) {
        CURRENT.set(traceId);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
