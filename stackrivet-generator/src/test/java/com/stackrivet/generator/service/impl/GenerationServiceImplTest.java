package com.stackrivet.generator.service.impl;

import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenFileEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.generation.GenerationOutput;
import com.stackrivet.generator.mapper.GenFileMapper;
import com.stackrivet.generator.mapper.GenHistoryMapper;
import com.stackrivet.generator.mapper.GenTableMapper;
import com.stackrivet.generator.service.GenTableService;
import com.stackrivet.generator.template.FreemarkerTemplateRenderer;
import com.stackrivet.generator.template.SingleCrudGenerator;
import com.stackrivet.generator.vo.GenApplyResultResponse;
import com.stackrivet.generator.vo.GenPreviewResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("GenerationServiceImpl · preview classification + overwrite protection")
class GenerationServiceImplTest {

    private GenTableService genTableService;
    private GenerationOutput output;
    private GenFileMapper fileMapper;
    private GenHistoryMapper historyMapper;
    private GenTableMapper tableMapper;
    private GenerationServiceImpl service;

    @BeforeEach
    void setUp() {
        genTableService = mock(GenTableService.class);
        output = mock(GenerationOutput.class);
        fileMapper = mock(GenFileMapper.class);
        historyMapper = mock(GenHistoryMapper.class);
        tableMapper = mock(GenTableMapper.class);
        IdGenerator idGenerator = mock(IdGenerator.class);
        when(idGenerator.newId(anyString())).thenReturn("X1");
        SingleCrudGenerator generator = new SingleCrudGenerator(new FreemarkerTemplateRenderer());
        service = new GenerationServiceImpl(genTableService, generator, output,
                fileMapper, historyMapper, tableMapper, idGenerator);

        when(genTableService.requireEntity("G1")).thenReturn(table());
        when(genTableService.columnsOf("G1")).thenReturn(columns());
        TenantContext.set("default");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private GenTableEntity table() {
        GenTableEntity t = new GenTableEntity();
        t.setId("G1"); t.setTenantId("default"); t.setTableName("biz_order"); t.setTableComment("Orders");
        t.setClassName("Order"); t.setModuleName("order"); t.setFeatureName("order");
        t.setPackageName("com.stackrivet.order"); t.setTemplateType("single"); t.setStatus("draft");
        return t;
    }

    private List<GenColumnEntity> columns() {
        GenColumnEntity id = new GenColumnEntity();
        id.setColumnName("id"); id.setColumnType("varchar"); id.setJavaType("String"); id.setTsType("string");
        id.setFieldName("id"); id.setFieldLabel("ID"); id.setControlType("input");
        id.setPrimaryKey(true); id.setNullable(false); id.setListVisible(false); id.setFormVisible(false);
        id.setQueryEnabled(false); id.setQueryType("eq"); id.setSortOrder(0);
        GenColumnEntity title = new GenColumnEntity();
        title.setColumnName("title"); title.setColumnType("varchar"); title.setJavaType("String"); title.setTsType("string");
        title.setFieldName("title"); title.setFieldLabel("Title"); title.setControlType("input");
        title.setPrimaryKey(false); title.setNullable(false); title.setListVisible(true); title.setFormVisible(true);
        title.setQueryEnabled(false); title.setQueryType("eq"); title.setSortOrder(1);
        return List.of(id, title);
    }

    @Test
    @DisplayName("preview: empty workspace -> every file CREATE + a preview history row")
    void preview_allCreate() {
        when(output.currentHash(anyString())).thenReturn(Optional.empty());
        List<GenPreviewResponse> previews = service.preview("G1");
        assertThat(previews).isNotEmpty();
        assertThat(previews).allSatisfy(p -> assertThat(p.status()).isEqualTo(GenPreviewResponse.CREATE));
        verify(historyMapper).insert(any(com.stackrivet.generator.entity.GenHistoryEntity.class));
    }

    @Test
    @DisplayName("apply without overwrite skips user-modified files; with overwrite writes them")
    void apply_overwriteProtection() {
        // File exists on disk with a hash that does not match any tracked record -> user-modified -> SKIP.
        when(output.currentHash(anyString())).thenReturn(Optional.of("user-edited-hash"));
        when(fileMapper.selectOne(any())).thenReturn(null);

        GenApplyResultResponse noOverwrite = service.apply("G1", false);
        assertThat(noOverwrite.applied()).isZero();
        assertThat(noOverwrite.skipped()).isGreaterThan(0);
        verify(output, never()).write(anyString(), anyString());

        GenApplyResultResponse forced = service.apply("G1", true);
        assertThat(forced.applied()).isGreaterThan(0);
        assertThat(forced.skipped()).isZero();
        verify(output, org.mockito.Mockito.atLeastOnce()).write(anyString(), anyString());
    }

    @Test
    @DisplayName("classify: tracked + matching disk hash -> OVERWRITE")
    void classify_overwriteWhenUnchanged() {
        GenFileEntity rec = new GenFileEntity();
        rec.setContentHash("known-hash");
        when(output.currentHash("p")).thenReturn(Optional.of("known-hash"));
        when(fileMapper.selectOne(any())).thenReturn(rec);
        String status = service.classify("G1",
                new com.stackrivet.generator.template.GeneratedFile("p", "backend", "content"));
        assertThat(status).isEqualTo(GenPreviewResponse.OVERWRITE);
    }

    @Test
    @DisplayName("classify: partial-apply recovery · disk == render but NO db record -> OVERWRITE, not SKIP")
    void classify_partialApplyRecovery() {
        // apply() wrote the file, then the sr_gen_file insert failed: the file on disk
        // is exactly the rendered content, but there is no tracking record. The old
        // logic (rec == null) returned SKIP and silently stranded the partial apply.
        var f = new com.stackrivet.generator.template.GeneratedFile("p", "backend", "the-generated-body");
        when(output.currentHash("p"))
                .thenReturn(Optional.of(com.stackrivet.generator.generation.Sha256.of("the-generated-body")));
        when(fileMapper.selectOne(any())).thenReturn(null);   // record never persisted

        assertThat(service.classify("G1", f)).isEqualTo(GenPreviewResponse.OVERWRITE);
    }

    @Test
    @DisplayName("apply: concurrent insert race (uk_gen_file_table_path) → falls back to update, run still converges")
    void apply_concurrentInsertFallsBackToUpdate() {
        // Every file is a CREATE (nothing on disk), so each goes the insert path.
        when(output.currentHash(anyString())).thenReturn(Optional.empty());
        GenFileEntity raceWinner = new GenFileEntity();
        raceWinner.setId("F-existing");
        // First read sees no row; after the duplicate-key the re-read finds the row a
        // concurrent apply inserted between our select and insert.
        when(fileMapper.selectOne(any())).thenReturn(null, raceWinner);
        when(fileMapper.insert(any(GenFileEntity.class)))
                .thenThrow(new DuplicateKeyException("uk_gen_file_table_path"))
                .thenReturn(1);

        GenApplyResultResponse res = service.apply("G1", false);

        // No exception escaped on the unique-key collision, and the row was reconciled via update.
        assertThat(res.applied()).isGreaterThan(0);
        verify(fileMapper, org.mockito.Mockito.atLeastOnce()).updateById(any(GenFileEntity.class));
    }
}
