package com.stackrivet.system.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.system.user.entity.SysUserEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUserEntity> {
}
