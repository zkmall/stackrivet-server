package com.stackrivet.demo.ticket.vo;

import com.stackrivet.demo.ticket.entity.TicketEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Generated response view for Tickets (template single-crud 1.0.0). */
public record TicketResponse(
        String id,
        String tenantId,
        String title,
        String description,
        Integer priority,
        BigDecimal amount,
        Boolean urgent,
        LocalDate dueOn,
        String status,
        LocalDateTime createdAt
) {
    public static TicketResponse from(TicketEntity e) {
        if (e == null) return null;
        return new TicketResponse(
                e.getId(),
                e.getTenantId(),
                e.getTitle(),
                e.getDescription(),
                e.getPriority(),
                e.getAmount(),
                e.getUrgent(),
                e.getDueOn(),
                e.getStatus(),
                e.getCreatedAt()
        );
    }
}
