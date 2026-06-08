package com.stackrivet.system.dept.service;

import com.stackrivet.system.dept.dto.DeptCreateRequest;
import com.stackrivet.system.dept.dto.DeptUpdateRequest;
import com.stackrivet.system.dept.entity.SysDeptEntity;
import com.stackrivet.system.dept.vo.DeptTreeNode;

import java.util.List;

public interface SysDeptService {

    /** All non-deleted depts, ordered (parent_id IS NULL DESC, sort_order ASC, created_at ASC). */
    List<SysDeptEntity> listAll();

    /** Returns the tree forest assembled in memory from a single SELECT. */
    List<DeptTreeNode> tree();

    SysDeptEntity getById(String id);

    SysDeptEntity create(DeptCreateRequest request);

    SysDeptEntity update(String id, DeptUpdateRequest request);

    void delete(String id);
}
