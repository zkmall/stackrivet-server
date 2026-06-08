package com.stackrivet.demo.ticket.dto;

import com.stackrivet.common.web.PageQuery;

/** Generated paged query for Tickets (template single-crud 1.0.0). */
public record TicketQueryRequest(
        String title,
        Integer priority,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
