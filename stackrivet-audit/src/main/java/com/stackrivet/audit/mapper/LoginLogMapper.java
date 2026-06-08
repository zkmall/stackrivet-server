package com.stackrivet.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.audit.entity.LoginLogEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginLogMapper extends BaseMapper<LoginLogEntity> {
}
