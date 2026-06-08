package com.stackrivet.system.post.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.post.dto.PostCreateRequest;
import com.stackrivet.system.post.dto.PostUpdateRequest;
import com.stackrivet.system.post.entity.SysPostEntity;
import com.stackrivet.system.post.mapper.SysPostMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SysPostServiceImpl · CRUD invariants")
class SysPostServiceImplTest {

    @Mock SysPostMapper mapper;
    SysPostServiceImpl service;

    @BeforeEach
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext.
        TenantContext.set("default");
        service = new SysPostServiceImpl(mapper,
                new com.stackrivet.common.id.SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("getById · 404 on missing")
    void getById_404() {
        when(mapper.selectById("PX")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("PX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_POST_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("create · duplicate code → 409")
    @SuppressWarnings("unchecked")
    void create_duplicate_409() {
        SysPostEntity existing = new SysPostEntity();
        existing.setCode("ENG_MGR");
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        PostCreateRequest r = new PostCreateRequest("ENG_MGR", "Engineering Manager", 0, null);
        assertThatThrownBy(() -> service.create(r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_POST_DUPLICATED_409"));
        verify(mapper, never()).insert(any(SysPostEntity.class));
    }

    @Test
    @DisplayName("create · happy path · J-prefix id, defaults applied")
    @SuppressWarnings("unchecked")
    void create_happy_defaults() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysPostEntity.class))).thenReturn(1);
        PostCreateRequest r = new PostCreateRequest("DEV", "Developer", null, null);
        SysPostEntity result = service.create(r);
        ArgumentCaptor<SysPostEntity> captor = ArgumentCaptor.forClass(SysPostEntity.class);
        verify(mapper, times(1)).insert(captor.capture());
        SysPostEntity inserted = captor.getValue();
        assertThat(inserted.getId()).startsWith("J").hasSize(32);
        assertThat(inserted.getTenantId()).isEqualTo("default");
        assertThat(inserted.getSortOrder()).isZero();
        assertThat(inserted.getStatus()).isEqualTo("active");
        assertThat(result).isSameAs(inserted);
    }

    @Test
    @DisplayName("update · 404 on missing")
    void update_404() {
        when(mapper.selectById("PX")).thenReturn(null);
        PostUpdateRequest r = new PostUpdateRequest("NewName", null, null);
        assertThatThrownBy(() -> service.update("PX", r))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_POST_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("update · partial merge")
    void update_partial() {
        SysPostEntity existing = new SysPostEntity();
        existing.setId("J1");
        existing.setCode("DEV");
        existing.setName("Developer");
        existing.setSortOrder(10);
        existing.setStatus("active");
        when(mapper.selectById("J1")).thenReturn(existing);
        when(mapper.updateById(any(SysPostEntity.class))).thenReturn(1);
        PostUpdateRequest r = new PostUpdateRequest(null, null, "disabled");
        SysPostEntity result = service.update("J1", r);
        assertThat(result.getName()).isEqualTo("Developer");        // untouched
        assertThat(result.getStatus()).isEqualTo("disabled");       // applied
        assertThat(result.getSortOrder()).isEqualTo(10);
    }

    @Test
    @DisplayName("delete · happy + 404 paths")
    void delete_paths() {
        when(mapper.selectById("J404")).thenReturn(null);
        assertThatThrownBy(() -> service.delete("J404"))
                .isInstanceOf(BusinessException.class);

        SysPostEntity existing = new SysPostEntity();
        existing.setId("J9");
        when(mapper.selectById("J9")).thenReturn(existing);
        when(mapper.deleteById((java.io.Serializable) "J9")).thenReturn(1);
        service.delete("J9");
        verify(mapper).deleteById((java.io.Serializable) "J9");
    }
}
