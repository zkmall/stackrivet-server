package com.stackrivet.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.audit.entity.ExceptionLogEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExceptionLogMapper extends BaseMapper<ExceptionLogEntity> {
}
