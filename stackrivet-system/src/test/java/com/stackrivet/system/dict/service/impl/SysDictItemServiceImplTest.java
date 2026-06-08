package com.stackrivet.system.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.system.dict.dto.DictItemCreateRequest;
import com.stackrivet.system.dict.dto.DictItemUpdateRequest;
import com.stackrivet.system.dict.entity.SysDictItemEntity;
import com.stackrivet.system.dict.entity.SysDictTypeEntity;
import com.stackrivet.system.dict.mapper.SysDictItemMapper;
import com.stackrivet.system.dict.mapper.SysDictTypeMapper;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SysDictItemServiceImpl} business rules.
 * <p>
 * Covers invariants without a database:
 * <ul>
 *   <li>parent type existence guard → 404 on missing type</li>
 *   <li>uniqueness on {@code (dict_type_id, value)} → 409</li>
 *   <li>default {@code sort_order} = max + 10 (or 10 when empty)</li>
 *   <li>404 on unknown item id</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysDictItemServiceImpl · business rules")
class SysDictItemServiceImplTest {

    @Mock SysDictItemMapper itemMapper;
    @Mock SysDictTypeMapper typeMapper;

    SysDictItemServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SysDictItemServiceImpl(itemMapper, typeMapper,
                new com.stackrivet.common.id.SnowflakeIdGenerator());
    }

    @Test
    @DisplayName("create · throws 404 when parent type does not exist")
    void create_throws_404_when_type_missing() {
        when(typeMapper.selectById("DX")).thenReturn(null);
        DictItemCreateRequest req = new DictItemCreateRequest("Active", "active", "success", 10, "active");

        assertThatThrownBy(() -> service.create("DX", req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_TYPE_NOT_FOUND_404"));
        verify(itemMapper, never()).insert(any(SysDictItemEntity.class));
    }

    @Test
    @DisplayName("create · throws 409 on duplicate (dict_type_id, value)")
    @SuppressWarnings("unchecked")
    void create_throws_409_on_duplicate_value() {
        SysDictTypeEntity type = new SysDictTypeEntity();
        type.setId("D000000001");
        when(typeMapper.selectById("D000000001")).thenReturn(type);

        SysDictItemEntity existing = new SysDictItemEntity();
        existing.setValue("active");
        when(itemMapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        DictItemCreateRequest req = new DictItemCreateRequest("Active", "active", "success", null, null);
        assertThatThrownBy(() -> service.create("D000000001", req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_DUPLICATED_409"));
        verify(itemMapper, never()).insert(any(SysDictItemEntity.class));
    }

    @Test
    @DisplayName("create · default sort_order = 10 when the type has no items")
    @SuppressWarnings("unchecked")
    void create_default_sort_order_on_empty_type() {
        SysDictTypeEntity type = new SysDictTypeEntity();
        type.setId("D000000001");
        when(typeMapper.selectById("D000000001")).thenReturn(type);
        // first selectOne: uniqueness check → null (no dup)
        // second selectOne: nextSortOrder → null (no rows)
        when(itemMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(itemMapper.insert(any(SysDictItemEntity.class))).thenReturn(1);

        DictItemCreateRequest req = new DictItemCreateRequest("Active", "active", "success", null, null);
        service.create("D000000001", req);

        ArgumentCaptor<SysDictItemEntity> captor = ArgumentCaptor.forClass(SysDictItemEntity.class);
        verify(itemMapper, times(1)).insert(captor.capture());
        assertThat(captor.getValue().getSortOrder()).isEqualTo(10);
        assertThat(captor.getValue().getId()).startsWith("I").hasSize(32);
        assertThat(captor.getValue().getStatus()).isEqualTo("active"); // default
    }

    @Test
    @DisplayName("create · default sort_order = existing_max + 10")
    @SuppressWarnings("unchecked")
    void create_default_sort_order_increments() {
        SysDictTypeEntity type = new SysDictTypeEntity();
        type.setId("D000000001");
        when(typeMapper.selectById("D000000001")).thenReturn(type);

        SysDictItemEntity max = new SysDictItemEntity();
        max.setSortOrder(30);
        // first selectOne: uniqueness check returns null; second returns max
        when(itemMapper.selectOne(any(Wrapper.class)))
                .thenReturn(null)   // uniqueness check
                .thenReturn(max);   // nextSortOrder lookup
        when(itemMapper.insert(any(SysDictItemEntity.class))).thenReturn(1);

        DictItemCreateRequest req = new DictItemCreateRequest("New", "new_value", null, null, null);
        service.create("D000000001", req);

        ArgumentCaptor<SysDictItemEntity> captor = ArgumentCaptor.forClass(SysDictItemEntity.class);
        verify(itemMapper).insert(captor.capture());
        assertThat(captor.getValue().getSortOrder()).isEqualTo(40);
    }

    @Test
    @DisplayName("update · merges only non-null fields")
    void update_partial() {
        SysDictItemEntity existing = new SysDictItemEntity();
        existing.setId("I000000001");
        existing.setDictTypeId("D000000001");
        existing.setLabel("Active");
        existing.setValue("active");
        existing.setColor("success");
        existing.setSortOrder(10);
        existing.setStatus("active");
        when(itemMapper.selectById("I000000001")).thenReturn(existing);
        // parent type resolves in the caller's tenant (typeMapper is tenant-filtered)
        when(typeMapper.selectById("D000000001")).thenReturn(typeIn("D000000001"));
        when(itemMapper.updateById(any(SysDictItemEntity.class))).thenReturn(1);

        // only update color
        DictItemUpdateRequest req = new DictItemUpdateRequest(null, "info", null, null);
        SysDictItemEntity result = service.update("I000000001", req);

        assertThat(result.getLabel()).isEqualTo("Active");  // unchanged
        assertThat(result.getColor()).isEqualTo("info");    // applied
        assertThat(result.getValue()).isEqualTo("active");  // immutable, unchanged
    }

    @Test
    @DisplayName("delete · happy path")
    void delete_happy_path() {
        SysDictItemEntity existing = new SysDictItemEntity();
        existing.setId("I000000099");
        existing.setDictTypeId("D000000001");
        when(itemMapper.selectById("I000000099")).thenReturn(existing);
        when(typeMapper.selectById("D000000001")).thenReturn(typeIn("D000000001"));
        when(itemMapper.deleteById(eq("I000000099"))).thenReturn(1);

        service.delete("I000000099");
        verify(itemMapper, times(1)).deleteById("I000000099");
    }

    @Test
    @DisplayName("update · tenant isolation: a cross-tenant item id is rejected as 404, no write")
    void update_rejects_cross_tenant_item() {
        // sr_sys_dict_item is interceptor-ignored, so selectById returns the foreign item...
        SysDictItemEntity foreign = new SysDictItemEntity();
        foreign.setId("I000000200");
        foreign.setDictTypeId("D000000999"); // a dict type owned by ANOTHER tenant
        when(itemMapper.selectById("I000000200")).thenReturn(foreign);
        // ...but its parent type is not in the caller's tenant, so the tenant-filtered
        // typeMapper.selectById returns null → the item must read as not-found.
        when(typeMapper.selectById("D000000999")).thenReturn(null);

        assertThatThrownBy(() -> service.update("I000000200", new DictItemUpdateRequest("x", null, null, null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_NOT_FOUND_404"));
        verify(itemMapper, never()).updateById(any(SysDictItemEntity.class));
    }

    @Test
    @DisplayName("delete · tenant isolation: a cross-tenant item id is rejected as 404, no delete")
    void delete_rejects_cross_tenant_item() {
        SysDictItemEntity foreign = new SysDictItemEntity();
        foreign.setId("I000000201");
        foreign.setDictTypeId("D000000999");
        when(itemMapper.selectById("I000000201")).thenReturn(foreign);
        when(typeMapper.selectById("D000000999")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("I000000201"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_NOT_FOUND_404"));
        verify(itemMapper, never()).deleteById(anyString());
    }

    private static SysDictTypeEntity typeIn(String id) {
        SysDictTypeEntity t = new SysDictTypeEntity();
        t.setId(id);
        return t;
    }

    @Test
    @DisplayName("delete · throws 404 when item id not found")
    void delete_throws_404_when_missing() {
        when(itemMapper.selectById("IX")).thenReturn(null);
        assertThatThrownBy(() -> service.delete("IX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_DICT_ITEM_NOT_FOUND_404"));
    }
}
