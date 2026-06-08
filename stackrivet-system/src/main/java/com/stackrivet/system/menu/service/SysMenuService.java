package com.stackrivet.system.menu.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.menu.dto.MenuCreateRequest;
import com.stackrivet.system.menu.dto.MenuQueryRequest;
import com.stackrivet.system.menu.dto.MenuUpdateRequest;
import com.stackrivet.system.menu.entity.SysMenuEntity;
import com.stackrivet.system.menu.vo.MenuTreeNode;

import java.util.List;

public interface SysMenuService {

    Page<SysMenuEntity> page(MenuQueryRequest query);

    List<SysMenuEntity> listAll();

    List<MenuTreeNode> tree();

    SysMenuEntity getById(String id);

    SysMenuEntity create(MenuCreateRequest request);

    SysMenuEntity update(String id, MenuUpdateRequest request);

    void delete(String id);
}
