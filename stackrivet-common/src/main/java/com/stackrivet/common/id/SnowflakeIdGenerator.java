package com.stackrivet.common.id;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Default {@link IdGenerator} implementation.
 * <p>
 * Format (32 chars):
 * <pre>
 *   [prefix:1][hex-millis:13][hex-counter:6][hex-rand:12]
 *      X    1a4b2c8de9f00  0001f7   8c7d52e9a30b
 * </pre>
 * <ul>
 *   <li>{@code millis}: epoch milliseconds, big-endian hex, 13 chars covers
 *       past year 4253. Because this timestamp is the leading field, IDs sort
 *       lexicographically into time order down to millisecond granularity (the
 *       trailing counter + random fields are not ordered within the same ms)</li>
 *   <li>{@code counter}: process-local {@link AtomicLong} mod 16^6 = 16M,
 *       guarantees uniqueness within the same millisecond on this JVM</li>
 *   <li>{@code rand}: 48-bit thread-safe random from {@link java.util.concurrent.ThreadLocalRandom},
 *       buffers against JVM restart counter resets</li>
 * </ul>
 * Total = 1 + 13 + 6 + 12 = 32 chars.
 * <p>
 * Not a full Twitter snowflake (no machine-id register, no clock-rollback
 * guard) — adequate for single-process community edition. For a
 * multi-process Pro / Enterprise deployment, ship a different {@code IdGenerator}
 * bean (Sonyflake, MongoDB ObjectId, or a Redis-INCR-backed counter).
 */
@Component
public class SnowflakeIdGenerator implements IdGenerator {

    private final AtomicLong counter = new AtomicLong();

    @Override
    public String newId(String prefix) {
        if (prefix == null || prefix.length() != 1) {
            throw new IllegalArgumentException("prefix must be a single ASCII character");
        }
        char c = prefix.charAt(0);
        if (c < 0x21 || c > 0x7E) {
            throw new IllegalArgumentException("prefix must be a printable ASCII character");
        }
        long millis = System.currentTimeMillis();
        long count = counter.incrementAndGet() & 0xFFFFFFL; // 24 bits = 6 hex chars
        long rand = java.util.concurrent.ThreadLocalRandom.current().nextLong() & 0xFFFFFFFFFFFFL; // 48 bits
        StringBuilder sb = new StringBuilder(32);
        sb.append(prefix);
        appendHex(sb, millis, 13);
        appendHex(sb, count,  6);
        appendHex(sb, rand,   12);
        return sb.toString();
    }

    private static void appendHex(StringBuilder sb, long value, int width) {
        String hex = Long.toHexString(value);
        for (int i = hex.length(); i < width; i++) sb.append('0');
        if (hex.length() > width) {
            sb.append(hex, hex.length() - width, hex.length()); // truncate left if overflow
        } else {
            sb.append(hex);
        }
    }
}
