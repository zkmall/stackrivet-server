package com.stackrivet.demo.ticket.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.demo.ticket.dto.TicketCreateRequest;
import com.stackrivet.demo.ticket.dto.TicketQueryRequest;
import com.stackrivet.demo.ticket.dto.TicketUpdateRequest;
import com.stackrivet.demo.ticket.entity.TicketEntity;
import com.stackrivet.demo.ticket.mapper.TicketMapper;
import com.stackrivet.demo.ticket.service.TicketService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Single-resource CRUD service implementation for Tickets. */
@Service
public class TicketServiceImpl implements TicketService {

    private final TicketMapper mapper;
    private final IdGenerator idGenerator;

    public TicketServiceImpl(TicketMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<TicketEntity> page(TicketQueryRequest query) {
        Page<TicketEntity> page = new Page<>(query.normalizedPage(), query.normalizedPageSize());
        LambdaQueryWrapper<TicketEntity> w = Wrappers.lambdaQuery();
        if (query.title() != null) {
            w.like(TicketEntity::getTitle, query.title());
        }
        if (query.priority() != null) {
            w.eq(TicketEntity::getPriority, query.priority());
        }
        if (query.status() != null) {
            w.eq(TicketEntity::getStatus, query.status());
        }
        return mapper.selectPage(page, w);
    }

    @Override
    public TicketEntity getById(String id) {
        TicketEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.TICKET_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public TicketEntity create(TicketCreateRequest request) {
        TicketEntity e = new TicketEntity();
        e.setId(idGenerator.newId("T"));
        e.setTenantId(TenantContext.required());
        e.setTitle(request.title());
        e.setDescription(request.description());
        e.setPriority(request.priority());
        e.setAmount(request.amount());
        e.setUrgent(request.urgent());
        e.setDueOn(request.dueOn());
        e.setStatus(request.status());
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public TicketEntity update(String id, TicketUpdateRequest request) {
        TicketEntity e = getById(id);
        if (request.title() != null) {
            e.setTitle(request.title());
        }
        if (request.description() != null) {
            e.setDescription(request.description());
        }
        if (request.priority() != null) {
            e.setPriority(request.priority());
        }
        if (request.amount() != null) {
            e.setAmount(request.amount());
        }
        if (request.urgent() != null) {
            e.setUrgent(request.urgent());
        }
        if (request.dueOn() != null) {
            e.setDueOn(request.dueOn());
        }
        if (request.status() != null) {
            e.setStatus(request.status());
        }
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public void delete(String id) {
        if (mapper.selectById(id) == null) {
            throw new BusinessException(ErrorCode.TICKET_NOT_FOUND_404, id);
        }
        mapper.deleteById(id);
    }
}
