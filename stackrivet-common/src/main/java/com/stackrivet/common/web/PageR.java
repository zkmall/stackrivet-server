package com.stackrivet.common.web;

import java.io.Serializable;
import java.util.List;
import java.util.function.Function;

/**
 * Unified pagination response body.
 * <pre>
 * { "items": [...], "page": 1, "pageSize": 20, "total": 0 }
 * </pre>
 * Default {@code pageSize} is 20; maximum is 200.
 *
 * @param <T> row type
 */
public final class PageR<T> implements Serializable {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 200;

    private final List<T> items;
    private final int page;
    private final int pageSize;
    private final long total;

    public PageR(List<T> items, int page, int pageSize, long total) {
        this.items = items;
        this.page = page;
        this.pageSize = pageSize;
        this.total = total;
    }

    /**
     * Build a page response from rows that are already the response type.
     */
    public static <T> PageR<T> of(List<T> items, long total, int page, int pageSize) {
        return new PageR<>(items, page, pageSize, total);
    }

    /**
     * Build a page response from fetched entities, mapping each to the response type.
     *
     * <p>Takes a {@link List} (the records of a fetched page) rather than a
     * MyBatis-Plus {@code IPage}, so {@code stackrivet-common} stays a dependency
     * leaf with no persistence-framework coupling (ArchUnit {@code common_is_leaf}).
     * Removes the {@code getRecords().stream().map(...).toList()} boilerplate that
     * was repeated in every list controller.
     */
    public static <E, T> PageR<T> of(List<E> rows, long total, int page, int pageSize,
                                     Function<E, T> mapper) {
        return new PageR<>(rows.stream().map(mapper).toList(), page, pageSize, total);
    }

    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getPageSize() { return pageSize; }
    public long getTotal() { return total; }
}
