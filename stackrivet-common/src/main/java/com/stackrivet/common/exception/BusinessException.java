package com.stackrivet.common.exception;

import java.text.MessageFormat;

/**
 * Base type for business-level errors that map to a structured API error response.
 * <p>
 * Error codes use the StackRivet prefix convention:
 * {@code AUTH_*}, {@code PERM_*}, {@code VALIDATION_*}, {@code SYSTEM_*},
 * {@code ASSET_*}, {@code GENERATOR_*}, {@code TASK_*}, {@code AUDIT_*}.
 * <p>
 * Prefer the {@link ErrorCode} constructors: they carry a bundle {@link #getMessageKey() key}
 * and {@link #getMessageArgs() args} so {@code GlobalExceptionHandler} can localize the
 * {@code message} field per request {@code Accept-Language}, while {@link #getMessage()} still
 * returns the rendered English string (so service-layer assertions and logs are unchanged).
 * The legacy {@code (String code, String message)} constructors are retained for backward
 * compatibility and degrade exactly as before (no key, no localization).
 */
public class BusinessException extends RuntimeException {

    private final String code;
    /** Bundle key ({@code error.<NAME>}) when thrown via {@link ErrorCode}; {@code null} for the legacy path. */
    private final String messageKey;
    /** Raw English template (with {@code {n}}) for the handler's fallback; {@code null} for the legacy path. */
    private final String messageTemplate;
    /** MessageFormat args; {@code null} when empty or for the legacy path. */
    private final Object[] messageArgs;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
        this.messageKey = null;
        this.messageTemplate = null;
        this.messageArgs = null;
    }

    public BusinessException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.messageKey = null;
        this.messageTemplate = null;
        this.messageArgs = null;
    }

    /**
     * Throw a registered error situation, interpolating {@code args} into the English template
     * (and, at the handler, into the localized template) via {@link MessageFormat}.
     */
    public BusinessException(ErrorCode error, Object... args) {
        super(render(error.defaultMessage(), normalize(args)));
        this.code = error.code();
        this.messageKey = error.messageKey();
        this.messageTemplate = error.defaultMessage();
        this.messageArgs = normalize(args);
    }

    /** As {@link #BusinessException(ErrorCode, Object...)} but preserving a causal exception. */
    public BusinessException(ErrorCode error, Throwable cause, Object... args) {
        super(render(error.defaultMessage(), normalize(args)), cause);
        this.code = error.code();
        this.messageKey = error.messageKey();
        this.messageTemplate = error.defaultMessage();
        this.messageArgs = normalize(args);
    }

    public String getCode() {
        return code;
    }

    /** The {@code error.<NAME>} bundle key to localize the message, or {@code null} for legacy throws. */
    public String getMessageKey() {
        return messageKey;
    }

    /** The raw English template (with {@code {n}} placeholders), or {@code null} for legacy throws. */
    public String getMessageTemplate() {
        return messageTemplate;
    }

    /** A defensive copy of the MessageFormat args, or {@code null} when there are none. */
    public Object[] getMessageArgs() {
        return messageArgs == null ? null : messageArgs.clone();
    }

    private static String render(String template, Object[] normalizedArgs) {
        return (normalizedArgs == null || normalizedArgs.length == 0)
                ? template
                : MessageFormat.format(template, normalizedArgs);
    }

    /**
     * Empty → {@code null}, and every arg is rendered to its {@link String#valueOf(Object) string}
     * form so {@link MessageFormat} never applies locale number/date formatting (e.g. a digit-group
     * separator for {@code 1000}) — keeping the output byte-identical to the original
     * {@code "..." + value} string concatenation.
     */
    private static Object[] normalize(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        Object[] out = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            out[i] = String.valueOf(args[i]);
        }
        return out;
    }
}
