package com.stackrivet.demo.ticket.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.demo.ticket.dto.TicketCreateRequest;
import com.stackrivet.demo.ticket.dto.TicketQueryRequest;
import com.stackrivet.demo.ticket.dto.TicketUpdateRequest;
import com.stackrivet.demo.ticket.entity.TicketEntity;

/** Generated service for Tickets (template single-crud 1.0.0). */
public interface TicketService {

    Page<TicketEntity> page(TicketQueryRequest query);

    TicketEntity getById(String id);

    TicketEntity create(TicketCreateRequest request);

    TicketEntity update(String id, TicketUpdateRequest request);

    void delete(String id);
}
