package com.stackrivet.demo.ticket.dto;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Generated update request for Tickets (null fields unchanged; template single-crud 1.0.0). */
public record TicketUpdateRequest(
        String title,
        String description,
        Integer priority,
        BigDecimal amount,
        Boolean urgent,
        LocalDate dueOn,
        String status
) {}
