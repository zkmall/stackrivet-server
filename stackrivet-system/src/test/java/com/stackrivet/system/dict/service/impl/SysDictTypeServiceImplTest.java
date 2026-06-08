package com.stackrivet.system.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.dict.dto.DictTypeCreateRequest;
import com.stackrivet.system.dict.dto.DictTypeQueryRequest;
import com.stackrivet.system.dict.dto.DictTypeUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictItemEntity;
import com.stackrivet.system.dict.entity.SysDictTypeEntity;
import com.stackrivet.system.dict.mapper.SysDictItemMapper;
import com.stackrivet.system.dict.mapper.SysDictTypeMapper;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SysDictTypeServiceImpl} business rules.
 * <p>
 * Covers invariants without a database:
 * <ul>
 *   <li>uniqueness on {@code (tenant_id, code)} → 409</li>
 *   <li>404 on unknown id (get / update / delete)</li>
 *   <li>delete refusal while items still reference the type → 409</li>
 *   <li>happy-path create with generated id + default {@code status='active'}</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysDictTypeServiceImpl · business rules")
class SysDictTypeServiceImplTest {

    @Mock SysDictTypeMapper typeMapper;
    @Mock SysDictItemMapper itemMapper;

    SysDictTypeServiceImpl service;

    @BeforeEach
    void setUp() {
        // multitenancy spec §1: every authenticated path sets TenantContext.
        TenantContext.set("default");
        service = new SysDictTypeServiceImpl(typeMapper, itemMapper,
                new com.stackrivet.common.id.SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("page · query is forwarded with pagination defaults")
    @SuppressWarnings("unchecked")
    void page_uses_default_size() {
        DictTypeQueryRequest q = new DictTypeQueryRequest(null, null, null, null);
        when(typeMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>(1, 20));
        service.page(q);
        ArgumentCaptor<Page<SysDictTypeEntity>> captor = ArgumentCaptor.forClass(Page.class);
        verify(typeMapper).selectPage(captor.capture(), any(Wrapper.class));
        assertThat(captor.getValue().getCurrent()).isEqualTo(1L);
        assertThat(captor.getValue().getSize()).isEqualTo(20L);
    }

    @Test
    @DisplayName("getById · throws 404 on unknown id")
    void getById_throws_404_when_missing() {
        when(typeMapper.selectById("DX")).thenReturn(null);
        assertThatThrownBy(() -> service.getById("DX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("create · refuses duplicate (tenant_id, code) with 409")
    @SuppressWarnings("unchecked")
    void create_throws_409_on_duplicate_code() {
        SysDictTypeEntity existing = new SysDictTypeEntity();
        existing.setCode("user_status");
        when(typeMapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        DictTypeCreateRequest req = new DictTypeCreateRequest("user_status", "User status", "active", null);
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_DUPLICATED_409"));
        verify(typeMapper, never()).insert(any(SysDictTypeEntity.class));
    }

    @Test
    @DisplayName("create · happy path assigns 'D'-prefixed id and default active status")
    @SuppressWarnings("unchecked")
    void create_happy_path() {
        when(typeMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(typeMapper.insert(any(SysDictTypeEntity.class))).thenReturn(1);

        DictTypeCreateRequest req = new DictTypeCreateRequest("payment_status", "Payment status", null, "test");
        SysDictTypeEntity result = service.create(req);

        ArgumentCaptor<SysDictTypeEntity> captor = ArgumentCaptor.forClass(SysDictTypeEntity.class);
        verify(typeMapper, times(1)).insert(captor.capture());
        SysDictTypeEntity inserted = captor.getValue();
        assertThat(inserted.getId()).startsWith("D").hasSize(32);
        assertThat(inserted.getCode()).isEqualTo("payment_status");
        assertThat(inserted.getTenantId()).isEqualTo("default");
        assertThat(inserted.getStatus()).isEqualTo("active"); // default applied
        assertThat(result).isSameAs(inserted);
    }

    @Test
    @DisplayName("update · throws 404 when id not found")
    void update_throws_404_when_missing() {
        when(typeMapper.selectById("DX")).thenReturn(null);
        DictTypeUpdateRequest req = new DictTypeUpdateRequest("new name", null, null);
        assertThatThrownBy(() -> service.update("DX", req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("update · only non-null fields are persisted")
    void update_merges_non_null_only() {
        SysDictTypeEntity existing = new SysDictTypeEntity();
        existing.setId("D000000001");
        existing.setName("Original");
        existing.setStatus("active");
        existing.setRemark("orig remark");
        when(typeMapper.selectById("D000000001")).thenReturn(existing);
        when(typeMapper.updateById(any(SysDictTypeEntity.class))).thenReturn(1);

        // name=null status="disabled" remark=null → only status changes
        DictTypeUpdateRequest req = new DictTypeUpdateRequest(null, "disabled", null);
        SysDictTypeEntity result = service.update("D000000001", req);

        assertThat(result.getName()).isEqualTo("Original");      // unchanged
        assertThat(result.getStatus()).isEqualTo("disabled");    // applied
        assertThat(result.getRemark()).isEqualTo("orig remark"); // unchanged
    }

    @Test
    @DisplayName("delete · refuses to delete type while items still reference it")
    @SuppressWarnings("unchecked")
    void delete_refused_when_items_exist() {
        SysDictTypeEntity existing = new SysDictTypeEntity();
        existing.setId("D000000001");
        when(typeMapper.selectById("D000000001")).thenReturn(existing);
        when(itemMapper.selectCount(any(Wrapper.class))).thenReturn(3L);

        assertThatThrownBy(() -> service.delete("D000000001"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_HAS_ITEMS_409"))
                .hasMessageContaining("3");
        verify(typeMapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    @DisplayName("delete · happy path when no items remain")
    @SuppressWarnings("unchecked")
    void delete_happy_path() {
        SysDictTypeEntity existing = new SysDictTypeEntity();
        existing.setId("D000000099");
        when(typeMapper.selectById("D000000099")).thenReturn(existing);
        when(itemMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(typeMapper.deleteById(eq("D000000099"))).thenReturn(1);

        service.delete("D000000099");
        verify(typeMapper, times(1)).deleteById("D000000099");
    }

    @Test
    @DisplayName("delete · throws 404 when id not found")
    void delete_throws_404_when_missing() {
        when(typeMapper.selectById("DX")).thenReturn(null);
        assertThatThrownBy(() -> service.delete("DX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_NOT_FOUND_404"));
        verify(itemMapper, never()).selectCount(any(Wrapper.class));
    }
}
