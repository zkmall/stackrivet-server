package com.stackrivet.system.param.vo;

import com.stackrivet.system.param.entity.SysParamEntity;

import java.time.LocalDateTime;

/**
 * Outbound parameter view. Applies value redaction for {@code encrypted=true}
 * rows (defence in depth — even before at-rest encryption ships, the
 * value never leaks through any API surface that goes through this VO).
 */
public record SysParamResponse(
        String id,
        String key,
        String value,
        String valueType,
        String scope,
        Boolean encrypted,
        String remark,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static final String REDACTED = "********";

    public static SysParamResponse from(SysParamEntity e) {
        if (e == null) return null;
        boolean isEncrypted = Boolean.TRUE.equals(e.getEncrypted());
        String safeValue = isEncrypted ? REDACTED : e.getValue();
        return new SysParamResponse(
                e.getId(), e.getParamKey(), safeValue,
                e.getValueType(), e.getScope(), e.getEncrypted(),
                e.getRemark(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
