package com.stackrivet.common.id;

/**
 * 32-char prefixed identifier generator for all entity primary keys.
 * <p>
 * Service implementations request {@code newId(prefix)} where {@code prefix}
 * is a single ASCII letter that identifies the kind of entity (per
 * conventions — {@code U} user · {@code R} role ·
 * {@code D} dict type · {@code I} dict item · {@code P} parameter ·
 * {@code X} department · {@code J} job/post · {@code O} operation log ·
 * {@code L} login log · {@code E} exception log).
 * <p>
 * The default implementation ({@link SnowflakeIdGenerator}) returns a
 * 32-char string composed of the 1-char prefix plus 31 hex characters
 * derived from a millisecond-precision timestamp, a process-local counter,
 * and a random suffix, giving roughly time-sortable IDs that are still safe
 * to use as primary keys (no clock-going-back collision under normal operation).
 * Replacing this SPI with a true Twitter-style snowflake later is a
 * non-breaking change because all call sites depend only on the SPI.
 *
 * <p>Additional prefixes already used by feature modules include
 * {@code A} asset, {@code G/C/F/H} generator metadata, {@code T} demo ticket,
 * and {@code K} task instance.
 */
public interface IdGenerator {

    /**
     * @param prefix single ASCII letter identifying the entity kind
     * @return a 32-character roughly time-sortable identifier starting
     *         with {@code prefix}
     * @throws IllegalArgumentException if {@code prefix} is not exactly one
     *         character or is non-ASCII
     */
    String newId(String prefix);
}
