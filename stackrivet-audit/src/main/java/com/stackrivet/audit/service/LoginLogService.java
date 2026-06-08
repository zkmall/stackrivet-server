package com.stackrivet.audit.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.LoginLogQueryRequest;
import com.stackrivet.audit.entity.LoginLogEntity;

public interface LoginLogService {

    /** Synchronous write — invoked by {@code LoginEventListener} on every authentication outcome. */
    void record(LoginLogEntity entity);

    Page<LoginLogEntity> page(LoginLogQueryRequest query);
}
