package com.stackrivet.generator.service.impl;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.generator.dto.GenColumnConfigRequest;
import com.stackrivet.generator.dto.GenTableImportRequest;
import com.stackrivet.generator.dto.GenTableUpdateRequest;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.mapper.GenColumnMapper;
import com.stackrivet.generator.mapper.GenTableMapper;
import com.stackrivet.generator.metadata.ColumnMeta;
import com.stackrivet.generator.metadata.MetadataReader;
import com.stackrivet.generator.metadata.TableMeta;
import com.stackrivet.generator.vo.GenColumnResponse;
import com.stackrivet.generator.vo.GenTableResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("GenTableServiceImpl · import + re-import guard + field config")
class GenTableServiceImplTest {

    private GenTableMapper tableMapper;
    private GenColumnMapper columnMapper;
    private MetadataReader metadataReader;
    private IdGenerator idGenerator;
    private GenTableServiceImpl service;

    @BeforeEach
    void setUp() {
        tableMapper = mock(GenTableMapper.class);
        columnMapper = mock(GenColumnMapper.class);
        metadataReader = mock(MetadataReader.class);
        idGenerator = mock(IdGenerator.class);
        service = new GenTableServiceImpl(tableMapper, columnMapper, metadataReader, idGenerator);
        TenantContext.set("default");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private TableMeta bizOrderMeta() {
        return new TableMeta("biz_order", "Orders", List.of(
                new ColumnMeta("id", "varchar", 32, false, true, "ID"),
                new ColumnMeta("title", "varchar", 255, false, false, "Title"),
                new ColumnMeta("amount", "decimal", 18, false, false, "Amount"),
                new ColumnMeta("created_at", "datetime", 0, true, false, null)));
    }

    @Test
    @DisplayName("import: maps types, strips prefix for className, sets form-visibility defaults")
    void importTable_mapsAndPersists() throws Exception {
        when(tableMapper.selectOne(any())).thenReturn(null);
        when(metadataReader.readTable("biz_order")).thenReturn(bizOrderMeta());
        when(idGenerator.newId(anyString())).thenReturn("G1", "C1", "C2", "C3", "C4");

        GenTableResponse vo = service.importTable(
                new GenTableImportRequest("biz_order", "biz_", null, null, "me", false));

        assertThat(vo.className()).isEqualTo("Order");            // prefix biz_ stripped
        assertThat(vo.tableComment()).isEqualTo("Orders");
        assertThat(vo.columns()).hasSize(4);
        verify(tableMapper).insert(any(GenTableEntity.class));
        verify(columnMapper, times(4)).insert(any(GenColumnEntity.class));

        GenColumnResponse amount = vo.columns().stream().filter(c -> c.columnName().equals("amount")).findFirst().orElseThrow();
        assertThat(amount.javaType()).isEqualTo("BigDecimal");
        assertThat(amount.tsType()).isEqualTo("string");
        assertThat(amount.controlType()).isEqualTo("number");
        assertThat(amount.formVisible()).isTrue();

        GenColumnResponse id = vo.columns().stream().filter(c -> c.columnName().equals("id")).findFirst().orElseThrow();
        assertThat(id.primaryKey()).isTrue();
        assertThat(id.formVisible()).isFalse();                   // pk + non-form column

        GenColumnResponse createdAt = vo.columns().stream().filter(c -> c.columnName().equals("created_at")).findFirst().orElseThrow();
        assertThat(createdAt.listVisible()).isFalse();            // audit column hidden by default
        assertThat(createdAt.formVisible()).isFalse();
    }

    @Test
    @DisplayName("import: hyphenated module slug derives a valid Java package")
    void importTable_hyphenModuleName_derivesValidPackage() throws Exception {
        when(tableMapper.selectOne(any())).thenReturn(null);
        when(metadataReader.readTable("biz_order")).thenReturn(bizOrderMeta());
        when(idGenerator.newId(anyString())).thenReturn("G1", "C1", "C2", "C3", "C4");

        GenTableResponse vo = service.importTable(
                new GenTableImportRequest("biz_order", "biz_", "user-profile", null, "me", false));

        assertThat(vo.moduleName()).isEqualTo("user-profile");
        assertThat(vo.packageName()).isEqualTo("com.stackrivet.user_profile");
    }

    @Test
    @DisplayName("re-import without overwrite throws 409")
    void reImport_withoutOverwrite_throws() {
        when(tableMapper.selectOne(any())).thenReturn(new GenTableEntity());

        assertThatThrownBy(() -> service.importTable(
                new GenTableImportRequest("biz_order", null, null, null, null, false)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already imported");
        verify(columnMapper, never()).insert(any(GenColumnEntity.class));
    }

    @Test
    @DisplayName("updateTable applies field config to a matched column")
    void updateTable_appliesColumnConfig() {
        GenTableEntity table = new GenTableEntity();
        table.setId("G1");
        table.setTenantId("default");
        when(tableMapper.selectById("G1")).thenReturn(table);

        GenColumnEntity title = new GenColumnEntity();
        title.setId("C2");
        title.setGenTableId("G1");
        title.setColumnName("title");
        title.setQueryEnabled(false);
        when(columnMapper.selectList(any())).thenReturn(List.of(title));

        service.updateTable("G1", new GenTableUpdateRequest(
                null, null, null, null, null, "generated",
                List.of(new GenColumnConfigRequest("title", "Order Title",
                        true, true, true, "like", "input", null, null, 5))));

        verify(tableMapper).updateById(any(GenTableEntity.class));
        verify(columnMapper).updateById(any(GenColumnEntity.class));
        assertThat(title.getQueryEnabled()).isTrue();
        assertThat(title.getQueryType()).isEqualTo("like");
        assertThat(title.getFieldLabel()).isEqualTo("Order Title");
    }

    @Test
    @DisplayName("updateTable: blank name fields are a no-op (never overwrite to empty)")
    void updateTable_blankNameFields_noOp() {
        GenTableEntity table = new GenTableEntity();
        table.setId("G1");
        table.setTenantId("default");
        table.setClassName("Order");
        table.setModuleName("order");
        table.setPackageName("com.stackrivet.order");
        when(tableMapper.selectById("G1")).thenReturn(table);

        // className/moduleName/packageName all blank — must leave the config intact,
        // not blank it out (which would generate Entity.java / db/migration/__... paths).
        service.updateTable("G1", new GenTableUpdateRequest("", "", null, "", null, null, null));

        assertThat(table.getClassName()).isEqualTo("Order");
        assertThat(table.getModuleName()).isEqualTo("order");
        assertThat(table.getPackageName()).isEqualTo("com.stackrivet.order");
    }
}
