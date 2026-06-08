package com.stackrivet.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.audit.entity.OperationLogEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLogEntity> {
}
