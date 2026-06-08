package com.stackrivet.app.web;

import com.stackrivet.audit.spi.AuditExceptionSpi;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.web.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Centralized exception → structured {@link R} response mapping.
 *
 * Status conventions:
 *   - 400 VALIDATION_*  bean validation / type conversion failures
 *   - 401 AUTH_*        any {@link AuthenticationException}
 *   - 403 PERM_403      {@link AccessDeniedException} from method security / data permission
 *   - 4xx/5xx as carried in {@link BusinessException#getCode()}
 *   - 500 SYSTEM_500    unhandled throwable
 *
 * <p>{@link AuditExceptionSpi} is injected as {@link Optional} so the app boots
 * cleanly even when the audit module is excluded from the classpath. When the
 * audit module is present, every 5xx business error and every unhandled
 * throwable is recorded to {@code sr_audit_exception_log}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Optional<AuditExceptionSpi> auditSpi;
    private final MessageSource messageSource;

    public GlobalExceptionHandler(Optional<AuditExceptionSpi> auditSpi, MessageSource messageSource) {
        this.auditSpi = auditSpi;
        this.messageSource = messageSource;
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<R<Void>> handleAuthentication(AuthenticationException ex) {
        log.debug("Authentication failed: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(R.error(ErrorCode.AUTH_401.code(), localize(ErrorCode.AUTH_401.messageKey(), ex.getMessage())));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<R<Void>> handleAccessDenied(AccessDeniedException ex) {
        log.debug("Access denied: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(R.error(ErrorCode.PERM_403.code(), localize(ErrorCode.PERM_403.messageKey(), ex.getMessage())));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<R<Void>> handleBeanValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(R.error(ErrorCode.VALIDATION_400.code(), message));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<R<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        return ResponseEntity.badRequest().body(R.error(ErrorCode.VALIDATION_400.code(), ex.getMessage()));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<R<Void>> handleBusiness(BusinessException ex, HttpServletRequest request) {
        HttpStatus status = inferStatus(ex.getCode());
        log.info("Business exception {} {}: {}", status.value(), ex.getCode(), ex.getMessage());
        // Only persist 5xx business errors to the audit log; 4xx are usually client
        // mistakes (validation, conflict, not-found) and would drown the table.
        if (status.is5xxServerError()) {
            auditSpi.ifPresent(spi -> spi.recordException(ex, request));
        }
        return ResponseEntity.status(status).body(R.error(ex.getCode(), localizeBusiness(ex)));
    }

    /**
     * Localize a business error's {@code message} when it was thrown via {@link ErrorCode}
     * (key + args present): resolve {@code error.<NAME>} in the request locale, interpolating
     * the runtime args. A legacy {@code (String, String)} throw has no key and degrades to the
     * raw English message exactly as before. The {@code code} field never localizes.
     */
    private String localizeBusiness(BusinessException ex) {
        String key = ex.getMessageKey();
        if (key == null) {
            return ex.getMessage();
        }
        // messageSource renders the (localized or template) string with the args; ex.getMessage()
        // is the already-rendered English string and serves as the ultimate fallback.
        String resolved = messageSource.getMessage(
                key, ex.getMessageArgs(), ex.getMessageTemplate(), LocaleContextHolder.getLocale());
        return (resolved == null || resolved.isBlank()) ? ex.getMessage() : resolved;
    }

    /**
     * No matching handler (Spring's static-resource fallthrough for an unknown
     * route). A non-existent endpoint is a client 404, not a server error: do
     * NOT log at error and do NOT pollute the exception audit log.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<R<Void>> handleNoResource(NoResourceFoundException ex) {
        log.debug("No matching resource: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(R.error(ErrorCode.NOT_FOUND_404.code(),
                        localize(ErrorCode.NOT_FOUND_404.messageKey(), "Resource not found")));
    }

    /**
     * DB unique-constraint / integrity violation (e.g. a username reused after a
     * soft-delete, or a create-time race on a unique field) — a 409 conflict, not
     * a 500. The message is deliberately generic: never echo the constraint name,
     * SQL, or column values (schema disclosure). Not audited as a 5xx.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<R<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.info("Data integrity violation mapped to CONFLICT_409");
        log.debug("Data integrity violation details", ex);
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(R.error(ErrorCode.CONFLICT_409.code(),
                        localize(ErrorCode.CONFLICT_409.messageKey(),
                                "The request conflicts with the current state of a resource (duplicate or constraint violation)")));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<R<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.debug("Method not supported: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(R.error(ErrorCode.METHOD_NOT_ALLOWED_405.code(),
                        localize(ErrorCode.METHOD_NOT_ALLOWED_405.messageKey(),
                                "HTTP method not supported for this endpoint")));
    }

    /**
     * Malformed/unreadable JSON body, missing required parameter, or a parameter
     * that fails type conversion — all client-side 400s in the VALIDATION_400
     * family, not server errors.
     */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<R<Void>> handleBadRequest(Exception ex) {
        log.debug("Bad request: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(R.error(ErrorCode.VALIDATION_400.code(),
                        localize(ErrorCode.VALIDATION_400.messageKey(), "Malformed or invalid request")));
    }

    /**
     * The uploaded file (or whole multipart request) exceeds
     * {@code spring.servlet.multipart.max-file-size} / {@code max-request-size}.
     * Spring's multipart layer raises this BEFORE the request reaches the asset
     * controller / {@code UploadPolicy}, so this is the only place to surface
     * the 413 — without it the request falls through to the catch-all
     * and is reported as a generic 500 "Internal server error". A client-side
     * size mistake, so not audited as a 5xx. The frontend pre-checks the
     * capabilities {@code maxFileSize} before uploading, making this a safety net.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<R<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.info("Upload rejected (413): payload exceeds the configured multipart limit");
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(R.error(ErrorCode.ASSET_TOO_LARGE_413.code(),
                        localize("error.upload.tooLarge", "Uploaded file exceeds the maximum allowed size")));
    }

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<R<Void>> handleUnexpected(Throwable ex, HttpServletRequest request) {
        log.error("Unhandled exception", ex);
        auditSpi.ifPresent(spi -> spi.recordException(ex, request));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(R.error(ErrorCode.SYSTEM_500.code(),
                        localize(ErrorCode.SYSTEM_500.messageKey(), "Internal server error")));
    }

    /**
     * Resolves {@code key} from the {@link MessageSource} in the current request
     * locale (driven by the {@code Accept-Language} header via the
     * {@code AcceptHeaderLocaleResolver} in {@code I18nConfig}). Returns
     * {@code fallback} when the key is absent — the {@code message} field
     * localizes, but a missing translation never changes behavior. The
     * {@code code} field is always the stable English token.
     */
    private String localize(String key, String fallback) {
        String resolved = messageSource.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
        return (resolved == null || resolved.isBlank()) ? fallback : resolved;
    }

    /**
     * Map a structured business-error code to an HTTP status. Codes follow the
     * "{MODULE}_{HTTP_STATUS}" or "{MODULE}_{REASON}" convention
     */
    private static HttpStatus inferStatus(String code) {
        if (code == null || code.isEmpty()) return HttpStatus.BAD_REQUEST;
        if (code.startsWith("AUTH"))       return HttpStatus.UNAUTHORIZED;
        if (code.startsWith("PERM"))       return HttpStatus.FORBIDDEN;
        if (code.endsWith("_409"))         return HttpStatus.CONFLICT;
        if (code.endsWith("_413"))         return HttpStatus.CONTENT_TOO_LARGE;
        if (code.endsWith("_415"))         return HttpStatus.UNSUPPORTED_MEDIA_TYPE;
        if (code.endsWith("_429"))         return HttpStatus.TOO_MANY_REQUESTS;
        if (code.endsWith("_404"))         return HttpStatus.NOT_FOUND;
        if (code.endsWith("_500"))         return HttpStatus.INTERNAL_SERVER_ERROR;
        return HttpStatus.BAD_REQUEST;
    }
}
