package com.stackrivet.audit.aspect;

import com.stackrivet.audit.entity.OperationLogEntity;
import com.stackrivet.audit.service.OperationLogService;
import com.stackrivet.audit.support.PrincipalIdResolver;
import com.stackrivet.audit.support.RequestContextSnapshot;
import com.stackrivet.audit.support.SensitiveDataRedactor;
import com.stackrivet.common.web.TraceIdHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;

/**
 * AOP trigger that emits one {@code sr_audit_operation_log} row per call into
 * any {@code com.stackrivet..controller..*} class method. The pointcut is
 * package-pattern based so the audit module never imports a business module
 * class — it observes the cross-cutting boundary, not the implementations.
 * <p>
 * Captured fields: HTTP method, path, operation summary (when an
 * {@code @Operation} annotation is present, otherwise the method name), the
 * resolved user id + username, IP, User-Agent, duration, success/failure,
 * and a redacted request-argument summary.
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);

    /**
     * Match any method in any class whose fully-qualified package is under
     * {@code com.stackrivet..controller..}. Spring controllers in every module
     * land here (system / security / audit / asset / generator / app …).
     */
    @Pointcut("execution(* com.stackrivet..controller..*(..))")
    public void anyController() {}

    private final OperationLogService operationLogService;

    public OperationLogAspect(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @Around("anyController()")
    public Object aroundController(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        Throwable thrown = null;
        Object result = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            thrown = t;
            throw t;
        } finally {
            try {
                writeRow(pjp, start, thrown);
            } catch (Throwable swallow) {
                // Never break the controller for audit failure.
                log.debug("audit operation log write failed: {}", swallow.toString());
            }
        }
    }

    private void writeRow(ProceedingJoinPoint pjp, long startMillis, Throwable thrown) {
        HttpServletRequest request = RequestContextSnapshot.currentRequest();
        if (request == null) return; // not a servlet request — skip (e.g. test invocation)

        OperationLogEntity row = new OperationLogEntity();
        row.setTraceId(TraceIdHolder.current());

        Authentication auth = PrincipalIdResolver.currentAuthentication();
        row.setUserId(PrincipalIdResolver.userId(auth));
        row.setUsername(PrincipalIdResolver.username(auth));

        row.setIp(RequestContextSnapshot.clientIp(request));
        row.setUserAgent(SensitiveDataRedactor.truncate(RequestContextSnapshot.userAgent(request)));
        row.setMethod(request.getMethod());
        row.setPath(RequestContextSnapshot.path(request));
        row.setOperation(resolveOperationName(pjp));
        row.setOperationType(inferOperationType(request.getMethod()));
        row.setRequestSummary(SensitiveDataRedactor.redact(formatArgs(pjp)));
        row.setResponseSummary(null); // intentionally skipped — body bound to response writer
        row.setSuccess(thrown == null);
        if (thrown != null) {
            // redact, not just truncate: an exception message can quote a sensitive
            // request value (e.g. "invalid password=..."), and this column is the
            // sibling of the already-redacted requestSummary.
            row.setErrorMessage(SensitiveDataRedactor.redact(
                    thrown.getClass().getSimpleName() + ": " + thrown.getMessage(),
                    SensitiveDataRedactor.ERROR_MESSAGE_MAX_LEN));
        }
        row.setDurationMs((int) (System.currentTimeMillis() - startMillis));

        operationLogService.record(row);
    }

    private static String resolveOperationName(ProceedingJoinPoint pjp) {
        if (pjp.getSignature() instanceof MethodSignature ms) {
            Method m = ms.getMethod();
            // Prefer the springdoc @Operation summary when present — read by reflection
            // to keep this module independent of the springdoc starter at compile time.
            try {
                Class<?> opAnno = Class.forName("io.swagger.v3.oas.annotations.Operation");
                @SuppressWarnings("unchecked")
                Class<? extends java.lang.annotation.Annotation> typed =
                        (Class<? extends java.lang.annotation.Annotation>) opAnno;
                java.lang.annotation.Annotation a = m.getAnnotation(typed);
                if (a != null) {
                    Method summary = opAnno.getMethod("summary");
                    Object val = summary.invoke(a);
                    if (val instanceof String s && !s.isEmpty()) return s;
                }
            } catch (Exception ignored) {
                // Annotation type not on the classpath, or accessor missing — fall through.
            }
            return m.getDeclaringClass().getSimpleName() + "#" + m.getName();
        }
        return pjp.getSignature().toShortString();
    }

    private static String inferOperationType(String httpMethod) {
        if (httpMethod == null) return null;
        return switch (httpMethod) {
            case "POST"   -> "create";
            case "PUT", "PATCH" -> "update";
            case "DELETE" -> "delete";
            case "GET", "HEAD" -> "read";
            default -> httpMethod.toLowerCase();
        };
    }

    private static String formatArgs(ProceedingJoinPoint pjp) {
        Object[] args = pjp.getArgs();
        if (args == null || args.length == 0) return "";
        return Arrays.stream(args)
                .map(OperationLogAspect::summarizeArg)
                .reduce((l, r) -> l + ", " + r)
                .orElse("");
    }

    /**
     * Request DTOs here are Java records, so we mask by component NAME rather than try
     * to parse secrets back out of toString() (which leaks a value such as
     * {@code password=a,b=c} no matter how clever the regex). A non-record arg falls
     * back to a capped toString(); the caller still runs {@link SensitiveDataRedactor}
     * over the whole summary as a second pass for those.
     */
    static String summarizeArg(Object a) {
        if (a == null) return "null";
        if (a.getClass().isRecord()) {
            return summarizeRecord(a);
        }
        String s = a.toString();
        // Cap each argument so a noisy toString() (large payloads, servlet / multipart
        // objects) does not bloat the request summary.
        return s.length() > 256 ? s.substring(0, 256) : s;
    }

    private static String summarizeRecord(Object record) {
        RecordComponent[] components = record.getClass().getRecordComponents();
        StringBuilder sb = new StringBuilder(record.getClass().getSimpleName()).append('[');
        for (int i = 0; i < components.length; i++) {
            if (i > 0) sb.append(", ");
            String name = components[i].getName();
            sb.append(name).append('=');
            if (SensitiveDataRedactor.isSensitiveKey(name)) {
                sb.append(SensitiveDataRedactor.MASK);
                continue;
            }
            String value;
            try {
                value = String.valueOf(components[i].getAccessor().invoke(record));
            } catch (ReflectiveOperationException e) {
                value = "?";
            }
            sb.append(value.length() > 128 ? value.substring(0, 128) : value);
        }
        return sb.append(']').toString();
    }
}
