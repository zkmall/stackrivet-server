package com.stackrivet.demo.ticket.service;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import com.stackrivet.demo.ticket.dto.TicketCreateRequest;
import com.stackrivet.demo.ticket.entity.TicketEntity;
import com.stackrivet.demo.ticket.mapper.TicketMapper;
import com.stackrivet.demo.ticket.service.impl.TicketServiceImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Generated baseline test for Tickets (template single-crud 1.0.0). */
class TicketServiceTest {

    private final TicketMapper mapper = mock(TicketMapper.class);
    private final IdGenerator idGenerator = mock(IdGenerator.class);
    private final TicketServiceImpl service = new TicketServiceImpl(mapper, idGenerator);

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void getById_notFound_throws() {
        when(mapper.selectById("missing")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("missing")).isInstanceOf(BusinessException.class);
    }

    @Test
    void create_insertsRow() {
        TenantContext.set("default");
        when(idGenerator.newId("T")).thenReturn("T1");
        TicketCreateRequest request = new TicketCreateRequest(null, null, null, null, null, null, null);
        service.create(request);
        verify(mapper).insert(any(TicketEntity.class));
    }
}
