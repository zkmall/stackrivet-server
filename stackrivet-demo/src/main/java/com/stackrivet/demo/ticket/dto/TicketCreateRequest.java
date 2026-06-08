package com.stackrivet.demo.ticket.dto;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Generated create request for Tickets (form fields only; template single-crud 1.0.0).
 * Non-nullable columns carry @NotBlank/@NotNull so the controller's @Valid actually enforces them.
 */
public record TicketCreateRequest(
        @NotBlank String title,
        String description,
        @NotNull Integer priority,
        BigDecimal amount,
        @NotNull Boolean urgent,
        LocalDate dueOn,
        @NotBlank String status
) {}
