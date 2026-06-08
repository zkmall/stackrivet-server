package com.stackrivet.observability.trace;

import com.stackrivet.common.web.TraceIdHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Per-request trace identifier filter.
 * <p>
 * Writes the per-request {@code traceId} into the ThreadLocal and the SLF4J MDC (an
 * observability baseline). Runs before the security filter chain so every log line — including
 * authentication failures — carries the same {@code traceId}.
 * <p>
 * Behavior:
 * <ul>
 *   <li>Accepts an inbound {@code X-Trace-Id} header (case-insensitive) for cross-service correlation;
 *       falls back to a fresh UUID-derived identifier when absent or syntactically invalid.</li>
 *   <li>Publishes the id to:
 *     <ul>
 *       <li>{@link MDC} under key {@value #MDC_KEY} so the existing log pattern
 *           {@code %X{traceId:-}} (configured in application.yml) renders it.</li>
 *       <li>{@link TraceIdHolder} so {@code R<T>} responses include it via {@code TraceIdHolder.current()}.</li>
 *       <li>Response header {@value #HEADER_NAME} so clients (and admin-ui) can echo it in error reports.</li>
 *     </ul>
 *   </li>
 *   <li>Cleans both MDC and TraceIdHolder in {@code finally} to avoid leaking state across pooled threads.</li>
 * </ul>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Trace-Id";
    public static final String MDC_KEY     = "traceId";

    /** Loose pattern that accepts UUIDs, ULIDs and OpenTelemetry-style hex traces. */
    private static final int  MIN_LEN = 8;
    private static final int  MAX_LEN = 64;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String incoming = request.getHeader(HEADER_NAME);
        String traceId = isAcceptable(incoming) ? incoming : generate();

        try {
            MDC.put(MDC_KEY, traceId);
            TraceIdHolder.set(traceId);
            response.setHeader(HEADER_NAME, traceId);
            chain.doFilter(request, response);
        } finally {
            TraceIdHolder.clear();
            MDC.remove(MDC_KEY);
        }
    }

    /** Compact, URL-safe id: first 16 hex chars of a UUIDv4 → fits typical 64-char log columns. */
    private static String generate() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private static boolean isAcceptable(String value) {
        if (value == null) return false;
        int len = value.length();
        if (len < MIN_LEN || len > MAX_LEN) return false;
        for (int i = 0; i < len; i++) {
            char c = value.charAt(i);
            // Allow [A-Za-z0-9_-]: covers UUID, ULID, hex traces, slug-ish ids.
            boolean ok = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '-' || c == '_';
            if (!ok) return false;
        }
        return true;
    }
}
