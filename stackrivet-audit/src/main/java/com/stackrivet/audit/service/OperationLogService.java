package com.stackrivet.audit.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.OperationLogQueryRequest;
import com.stackrivet.audit.entity.OperationLogEntity;

public interface OperationLogService {

    /** Synchronous write — invoked by {@code OperationLogAspect} after each protected request. */
    void record(OperationLogEntity entity);

    Page<OperationLogEntity> page(OperationLogQueryRequest query);
}
