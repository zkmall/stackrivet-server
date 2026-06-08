package com.stackrivet.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * Unified API response wrapper.
 * <pre>
 * { "code": "0", "message": "OK", "data": {...}, "traceId": "01J..." }
 * </pre>
 *
 *
 * @param <T> payload type
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class R<T> implements Serializable {

    public static final String OK_CODE = "0";
    public static final String OK_MESSAGE = "OK";

    private final String code;
    private final String message;
    private final T data;
    private final String traceId;

    private R(String code, String message, T data, String traceId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = traceId;
    }

    public static <T> R<T> ok() {
        return new R<>(OK_CODE, OK_MESSAGE, null, TraceIdHolder.current());
    }

    public static <T> R<T> ok(T data) {
        return new R<>(OK_CODE, OK_MESSAGE, data, TraceIdHolder.current());
    }

    public static <T> R<T> error(String code, String message) {
        return new R<>(code, message, null, TraceIdHolder.current());
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    public T getData() { return data; }
    public String getTraceId() { return traceId; }
}
