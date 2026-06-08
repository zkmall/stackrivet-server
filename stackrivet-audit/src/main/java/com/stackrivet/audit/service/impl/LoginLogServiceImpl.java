package com.stackrivet.audit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.LoginLogQueryRequest;
import com.stackrivet.audit.entity.LoginLogEntity;
import com.stackrivet.audit.mapper.LoginLogMapper;
import com.stackrivet.audit.service.LoginLogService;
import com.stackrivet.common.id.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class LoginLogServiceImpl implements LoginLogService {

    private final LoginLogMapper mapper;
    private final IdGenerator idGenerator;

    public LoginLogServiceImpl(LoginLogMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional
    public void record(LoginLogEntity entity) {
        if (entity.getId() == null) {
            entity.setId(idGenerator.newId("L"));
        }
        mapper.insert(entity);
    }

    @Override
    public Page<LoginLogEntity> page(LoginLogQueryRequest q) {
        Page<LoginLogEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<LoginLogEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.username())) {
            w.like(LoginLogEntity::getUsername, q.username());
        }
        if (q.success() != null) {
            w.eq(LoginLogEntity::getSuccess, q.success());
        }
        if (q.startTime() != null) {
            w.ge(LoginLogEntity::getCreatedAt, q.startTime());
        }
        if (q.endTime() != null) {
            w.le(LoginLogEntity::getCreatedAt, q.endTime());
        }
        w.orderByDesc(LoginLogEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

}
