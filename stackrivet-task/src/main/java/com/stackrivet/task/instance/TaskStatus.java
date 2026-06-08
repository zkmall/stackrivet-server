package com.stackrivet.task.instance;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;

import java.util.Locale;
import java.util.Set;

/**
 * State machine for {@code sr_task_instance}.
 */
public enum TaskStatus {

    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    RETRYING,
    CANCELLED,
    TIMEOUT;

    private static final Set<TaskStatus> TERMINAL = Set.of(SUCCESS, FAILED, CANCELLED, TIMEOUT);
    private static final Set<TaskStatus> ACTIVE = Set.of(PENDING, RUNNING, RETRYING);

    public static TaskStatus parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.TASK_STATUS_BLANK_400);
        }
        try {
            return TaskStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.TASK_STATUS_INVALID_400, value);
        }
    }

    public boolean isTerminal() {
        return TERMINAL.contains(this);
    }

    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    public boolean canStart() {
        return this == PENDING || this == RETRYING || this == RUNNING;
    }

    public boolean canCancel() {
        return this == PENDING || this == RUNNING || this == RETRYING || this == CANCELLED;
    }

    public boolean canRetry() {
        return this == FAILED || this == TIMEOUT;
    }
}
