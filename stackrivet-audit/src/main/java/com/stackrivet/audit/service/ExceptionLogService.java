package com.stackrivet.audit.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.ExceptionLogQueryRequest;
import com.stackrivet.audit.entity.ExceptionLogEntity;

public interface ExceptionLogService {

    /** Synchronous write — invoked by the SPI when {@code GlobalExceptionHandler} catches a 5xx / unhandled. */
    void record(ExceptionLogEntity entity);

    Page<ExceptionLogEntity> page(ExceptionLogQueryRequest query);
}
