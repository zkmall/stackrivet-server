package com.stackrivet.audit.support;

import java.util.regex.Pattern;

/**
 * Masks the values of any key matching {@code (?i)password|pwd|token|secret|captcha}
 * inside captured request / response summary strings, and truncates the result
 * to {@link #MAX_LEN} characters. Implements the redaction requirement
 * at the audit-log boundary.
 *
 * <p>Recognised input shapes:
 * <ul>
 *   <li>JSON-like {@code "password":"hunter2"} → value masked.</li>
 *   <li>JSON-like {@code "password": "hunter2"} (with space) → value masked.</li>
 *   <li>Query-string like {@code accessToken=eyJ...} → value masked.</li>
 *   <li>Loose {@code password = hunter2} → value masked.</li>
 * </ul>
 *
 * The matcher is intentionally permissive — false-positive masking is acceptable
 * (we lose forensic resolution but never leak a secret), false-negative is not.
 */
public final class SensitiveDataRedactor {

    /**
     * Output cap per audit row, matching the {@code varchar(512)} summary columns
     * defined in {@code V20260601_003__audit_tables.sql} (e.g. {@code request_summary},
     * {@code response_summary}, {@code user_agent}, {@code path}).
     */
    public static final int MAX_LEN = 512;

    /**
     * Cap for the narrower {@code sr_audit_operation_log.error_message} column
     * ({@code varchar(255)} in {@code V20260601_003}). A 256-511 char message would
     * pass the {@link #MAX_LEN} cap yet overflow this column on insert, so callers
     * writing {@code error_message} must truncate to this width.
     */
    public static final int ERROR_MESSAGE_MAX_LEN = 255;

    /** Mask string written in place of the original value. */
    public static final String MASK = "********";

    // Sensitive key fragment, case-insensitive and prefix/suffix tolerant: matches
    // `password` / `accessToken` / `apiSecret` / `recaptcha` / `clientSecret` /
    // `privateKey` / `api_key` / `ssn` etc. False-positive masking (e.g. masking
    // `passwordHint`) is acceptable — leaking a secret is not.
    private static final String KEY =
            "password|passwd|pwd|token|secret|captcha|credential"
            + "|privatekey|private_key|apikey|api_key|accesskey|access_key|otp|ssn";

    /** Matches a field/parameter NAME that contains a sensitive fragment (for structured masking). */
    private static final Pattern SENSITIVE_NAME = Pattern.compile("(?i)" + KEY);

    // The key + separator prefix common to both value shapes: optional quote, the
    // sensitive key fragment, optional quote, ':' or '=', surrounding whitespace.
    private static final String KEY_PREFIX = "(\"?\\w*(?:" + KEY + ")\\w*\"?\\s*[:=]\\s*)";

    // Pass 1 — a double-quoted value. Capture the WHOLE quoted span (including any
    // inner spaces / commas) so a value such as "my secret pass" is masked in full
    // rather than only up to its first space.
    private static final Pattern QUOTED_VALUE = Pattern.compile("(?i)" + KEY_PREFIX + "\"[^\"]*\"");

    // Pass 2 — an unquoted value. A value char is anything that is not a structural
    // delimiter (quote / ampersand / semicolon / brace / bracket / paren) or a line
    // break, PLUS a comma that is not immediately followed by another `key=`/`key:`
    // field. That makes spaces AND inner commas part of the value, so a multi-word or
    // comma-bearing secret (`password=my pass phrase`, `password=hunter,beta`) is
    // masked in full instead of leaking the tail after the first space/comma; the
    // value still stops at a real field boundary (`..., tenant=x`) and at \r\n, so it
    // never swallows the next field or a following stack-trace line. Over-masking the
    // odd token is acceptable; under-masking (leaking) is not.
    private static final Pattern UNQUOTED_VALUE = Pattern.compile(
            "(?i)" + KEY_PREFIX + "(?:[^\",&;}\\])\\r\\n]|,(?!\\s*\"?\\w+\"?\\s*[:=]))+");

    private SensitiveDataRedactor() {}

    /**
     * Redacts and truncates the supplied summary to {@link #MAX_LEN}. Null in → null out.
     */
    public static String redact(String summary) {
        return redact(summary, MAX_LEN);
    }

    /**
     * Redacts sensitive key/value pairs, then truncates to {@code maxLen}. Used for
     * columns wider than {@link #MAX_LEN} (e.g. the 2 KB exception stack digest) and
     * narrower ones (e.g. the {@code varchar(255)} error_message). Null in → null out.
     */
    public static String redact(String summary, int maxLen) {
        if (summary == null) return null;
        // Quoted values first so the unquoted pass cannot re-enter an already-masked
        // "********" span (its value class excludes the leading quote).
        String masked = QUOTED_VALUE.matcher(summary).replaceAll("$1\"" + MASK + "\"");
        masked = UNQUOTED_VALUE.matcher(masked).replaceAll("$1" + MASK);
        return truncate(masked, maxLen);
    }

    /**
     * Whether a field / parameter NAME denotes a secret (contains password, token,
     * secret, apiKey, ssn, …). Used for structured masking — masking a value by the
     * name of the field that holds it is exact, unlike parsing it back out of a
     * {@code toString()} string. Null → {@code false}.
     */
    public static boolean isSensitiveKey(String name) {
        return name != null && SENSITIVE_NAME.matcher(name).find();
    }

    /**
     * Truncates without redaction. Useful for fields that don't carry user
     * payloads (e.g. exception stack digests).
     */
    public static String truncate(String s) {
        return truncate(s, MAX_LEN);
    }

    /**
     * Truncates to an explicit max length, for columns narrower than {@link #MAX_LEN}
     * (e.g. {@code error_message}, see {@link #ERROR_MESSAGE_MAX_LEN}).
     */
    public static String truncate(String s, int maxLen) {
        if (s == null) return null;
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen);
    }
}
