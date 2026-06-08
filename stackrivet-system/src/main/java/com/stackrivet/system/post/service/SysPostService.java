package com.stackrivet.system.post.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.system.post.dto.PostCreateRequest;
import com.stackrivet.system.post.dto.PostQueryRequest;
import com.stackrivet.system.post.dto.PostUpdateRequest;
import com.stackrivet.system.post.entity.SysPostEntity;

public interface SysPostService {

    Page<SysPostEntity> page(PostQueryRequest query);

    SysPostEntity getById(String id);

    SysPostEntity create(PostCreateRequest request);

    SysPostEntity update(String id, PostUpdateRequest request);

    void delete(String id);
}
