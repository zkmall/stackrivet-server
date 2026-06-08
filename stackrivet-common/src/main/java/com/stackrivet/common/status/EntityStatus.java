package com.stackrivet.common.status;

/**
 * Lifecycle status shared by system entities (user / role / menu / dept / post / dict).
 * Single source of truth for the status codes persisted in {@code status} columns and
 * accepted by request DTOs — replaces the hand-copied {@code "active|disabled[|locked]"}
 * regexes that were duplicated across ~14 DTOs and the service-layer defaults
 * (one default writing per problem; never duplicate a
 * closed value set).
 *
 * <p>Not every entity uses every status — only users can be {@link #LOCKED}. Per-DTO
 * allowed subsets are declared type-safely via {@code @ValidStatus(allowed = {...})}
 * rather than by re-spelling a regex.
 */
public enum EntityStatus {

    /** Enabled / usable. The default for a newly created entity. */
    ACTIVE("active"),

    /** Administratively disabled. */
    DISABLED("disabled"),

    /** Locked (user-only — e.g. too many failed logins). */
    LOCKED("locked");

    private final String code;

    EntityStatus(String code) {
        this.code = code;
    }

    /** The persisted {@code status} string for this constant. */
    public String code() {
        return code;
    }

    /** True iff {@code code} is one of the defined status codes. */
    public static boolean isValidCode(String code) {
        if (code == null) {
            return false;
        }
        for (EntityStatus s : values()) {
            if (s.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    /** True iff {@code code} is exactly {@link #ACTIVE} — the gate used by the login path. */
    public static boolean isActive(String code) {
        return ACTIVE.code.equals(code);
    }
}
