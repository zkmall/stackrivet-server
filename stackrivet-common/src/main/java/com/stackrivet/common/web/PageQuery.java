package com.stackrivet.common.web;

/**
 * Pagination contract for list query requests.
 *
 * <p>Implement this on any paginated {@code XxxQueryRequest} record so the
 * {@code page} / {@code pageSize} normalization — and the platform-wide
 * {@value PageR#MAX_PAGE_SIZE}-row cap — lives in
 * exactly one place instead of being copy-pasted into every query DTO.
 *
 * <p>Records cannot extend a base class, so this is an interface with default
 * methods: a record that declares {@code Integer page} and {@code Integer pageSize}
 * components automatically satisfies {@link #page()} / {@link #pageSize()} and
 * inherits the normalization for free.
 *
 * <pre>{@code
 * public record TicketQueryRequest(String keyword, String status,
 *                                  Integer page, Integer pageSize)
 *         implements PageQuery { }
 * }</pre>
 *
 * <p>This is a deliberate alternative to an inherited {@code PageDomain} base
 * class: composition via a tiny interface, no inheritance, no shared mutable
 * state.
 */
public interface PageQuery {

    /** Raw 1-based page index from the client; may be {@code null}. */
    Integer page();

    /** Raw page size from the client; may be {@code null}. */
    Integer pageSize();

    /** 1-based page index, defaulting to 1 when absent or invalid. */
    default int normalizedPage() {
        Integer p = page();
        return (p == null || p < 1) ? 1 : p;
    }

    /**
     * Page size defaulting to {@link PageR#DEFAULT_PAGE_SIZE} when absent or
     * invalid, then clamped to {@link PageR#MAX_PAGE_SIZE}.
     */
    default int normalizedPageSize() {
        Integer s = pageSize();
        int size = (s == null || s < 1) ? PageR.DEFAULT_PAGE_SIZE : s;
        return Math.min(size, PageR.MAX_PAGE_SIZE);
    }
}
