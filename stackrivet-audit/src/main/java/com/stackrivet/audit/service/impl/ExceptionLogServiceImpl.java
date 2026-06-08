package com.stackrivet.audit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.ExceptionLogQueryRequest;
import com.stackrivet.audit.entity.ExceptionLogEntity;
import com.stackrivet.audit.mapper.ExceptionLogMapper;
import com.stackrivet.audit.service.ExceptionLogService;
import com.stackrivet.common.id.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ExceptionLogServiceImpl implements ExceptionLogService {

    private final ExceptionLogMapper mapper;
    private final IdGenerator idGenerator;

    public ExceptionLogServiceImpl(ExceptionLogMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional
    public void record(ExceptionLogEntity entity) {
        if (entity.getId() == null) {
            entity.setId(idGenerator.newId("E"));
        }
        mapper.insert(entity);
    }

    @Override
    public Page<ExceptionLogEntity> page(ExceptionLogQueryRequest q) {
        Page<ExceptionLogEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<ExceptionLogEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.traceId())) {
            w.eq(ExceptionLogEntity::getTraceId, q.traceId());
        }
        if (StringUtils.hasText(q.exceptionType())) {
            w.like(ExceptionLogEntity::getExceptionType, q.exceptionType());
        }
        if (StringUtils.hasText(q.path())) {
            w.like(ExceptionLogEntity::getPath, q.path());
        }
        if (q.startTime() != null) {
            w.ge(ExceptionLogEntity::getCreatedAt, q.startTime());
        }
        if (q.endTime() != null) {
            w.le(ExceptionLogEntity::getCreatedAt, q.endTime());
        }
        w.orderByDesc(ExceptionLogEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

}
