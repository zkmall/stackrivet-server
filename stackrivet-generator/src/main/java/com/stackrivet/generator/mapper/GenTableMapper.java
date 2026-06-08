package com.stackrivet.generator.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.generator.entity.GenTableEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GenTableMapper extends BaseMapper<GenTableEntity> {
}
