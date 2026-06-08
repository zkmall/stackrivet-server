package com.stackrivet.audit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.OperationLogQueryRequest;
import com.stackrivet.audit.entity.OperationLogEntity;
import com.stackrivet.audit.mapper.OperationLogMapper;
import com.stackrivet.audit.service.OperationLogService;
import com.stackrivet.common.id.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogMapper mapper;
    private final IdGenerator idGenerator;

    public OperationLogServiceImpl(OperationLogMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional
    public void record(OperationLogEntity entity) {
        if (entity.getId() == null) {
            entity.setId(idGenerator.newId("O"));
        }
        mapper.insert(entity);
    }

    @Override
    public Page<OperationLogEntity> page(OperationLogQueryRequest q) {
        Page<OperationLogEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<OperationLogEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(OperationLogEntity::getPath, q.keyword())
                    .or().like(OperationLogEntity::getOperation, q.keyword())
                    .or().like(OperationLogEntity::getUsername, q.keyword()));
        }
        if (StringUtils.hasText(q.userId())) {
            w.eq(OperationLogEntity::getUserId, q.userId());
        }
        if (StringUtils.hasText(q.operationType())) {
            w.eq(OperationLogEntity::getOperationType, q.operationType());
        }
        if (q.success() != null) {
            w.eq(OperationLogEntity::getSuccess, q.success());
        }
        if (q.startTime() != null) {
            w.ge(OperationLogEntity::getCreatedAt, q.startTime());
        }
        if (q.endTime() != null) {
            w.le(OperationLogEntity::getCreatedAt, q.endTime());
        }
        w.orderByDesc(OperationLogEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

}
