package com.stackrivet.generator.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.web.PageR;
import com.stackrivet.generator.dto.GenColumnConfigRequest;
import com.stackrivet.generator.dto.GenTableImportRequest;
import com.stackrivet.generator.dto.GenTableQueryRequest;
import com.stackrivet.generator.dto.GenTableUpdateRequest;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.mapper.GenColumnMapper;
import com.stackrivet.generator.mapper.GenTableMapper;
import com.stackrivet.generator.metadata.ColumnMeta;
import com.stackrivet.generator.metadata.MetadataReader;
import com.stackrivet.generator.metadata.TableMeta;
import com.stackrivet.generator.service.GenTableService;
import com.stackrivet.generator.support.NameConverter;
import com.stackrivet.generator.support.TypeMapper;
import com.stackrivet.generator.vo.DatabaseTableResponse;
import com.stackrivet.generator.vo.GenTableResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GenTableServiceImpl implements GenTableService {

    private final GenTableMapper tableMapper;
    private final GenColumnMapper columnMapper;
    private final MetadataReader metadataReader;
    private final IdGenerator idGenerator;

    public GenTableServiceImpl(GenTableMapper tableMapper,
                               GenColumnMapper columnMapper,
                               MetadataReader metadataReader,
                               IdGenerator idGenerator) {
        this.tableMapper = tableMapper;
        this.columnMapper = columnMapper;
        this.metadataReader = metadataReader;
        this.idGenerator = idGenerator;
    }

    @Override
    public PageR<DatabaseTableResponse> listDatabaseTables(int page, int pageSize, String keyword) {
        int p = page < 1 ? 1 : page;
        int size = pageSize < 1 ? 20 : Math.min(pageSize, 200);
        Set<String> imported = tableMapper.selectList(Wrappers.<GenTableEntity>lambdaQuery())
                .stream().map(GenTableEntity::getTableName).collect(Collectors.toSet());
        List<DatabaseTableResponse> all;
        try {
            all = metadataReader.listTables(imported).stream()
                    .filter(t -> !StringUtils.hasText(keyword)
                            || t.name().toLowerCase().contains(keyword.toLowerCase()))
                    .map(t -> new DatabaseTableResponse(t.name(), t.comment()))
                    .toList();
        } catch (SQLException e) {
            throw new BusinessException(ErrorCode.GENERATOR_METADATA_READ_FAILED_500, e.getMessage());
        }
        int from = Math.min((p - 1) * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageR<>(all.subList(from, to), p, size, all.size());
    }

    @Override
    @Transactional
    public GenTableResponse importTable(GenTableImportRequest req) {
        String tenant = TenantContext.required();
        GenTableEntity existing = tableMapper.selectOne(Wrappers.<GenTableEntity>lambdaQuery()
                .eq(GenTableEntity::getTableName, req.tableName()));
        if (existing != null && !req.overwriteOrFalse()) {
            throw new BusinessException(ErrorCode.GENERATOR_TABLE_DUPLICATED_409, req.tableName());
        }

        TableMeta meta = readTableOr404(req.tableName());

        String stripPrefix = req.stripPrefix();
        String className = NameConverter.toClassName(meta.name(), stripPrefix);
        String moduleName = StringUtils.hasText(req.moduleName())
                ? req.moduleName() : NameConverter.decapitalize(className);
        String packageName = StringUtils.hasText(req.packageName())
                ? req.packageName() : "com.stackrivet." + toDefaultPackageSegment(moduleName);

        GenTableEntity table = existing != null ? existing : new GenTableEntity();
        if (existing == null) {
            table.setId(idGenerator.newId("G"));
            table.setTenantId(tenant);
        }
        table.setTableName(meta.name());
        table.setTableComment(meta.comment());
        table.setClassName(className);
        table.setModuleName(moduleName);
        table.setFeatureName(NameConverter.decapitalize(className));
        table.setPackageName(packageName);
        table.setTemplateType("single");
        table.setAuthor(req.author());
        table.setStatus("draft");
        if (existing == null) {
            tableMapper.insert(table);
        } else {
            tableMapper.updateById(table);
            // Replace columns on overwrite (hard delete — config rows, not soft-deleted).
            columnMapper.delete(Wrappers.<GenColumnEntity>lambdaQuery()
                    .eq(GenColumnEntity::getGenTableId, table.getId()));
        }

        List<GenColumnEntity> columns = buildColumns(table.getId(), tenant, meta);
        columns.forEach(columnMapper::insert);
        return GenTableResponse.of(table, columns);
    }

    private List<GenColumnEntity> buildColumns(String genTableId, String tenant, TableMeta meta) {
        List<GenColumnEntity> columns = new ArrayList<>();
        int order = 0;
        for (ColumnMeta c : meta.columns()) {
            boolean nonForm = TypeMapper.isNonFormColumn(c.name());
            GenColumnEntity col = new GenColumnEntity();
            col.setId(idGenerator.newId("C"));
            col.setTenantId(tenant);
            col.setGenTableId(genTableId);
            col.setColumnName(c.name());
            col.setColumnType(c.dbType());
            col.setJavaType(TypeMapper.toJavaType(c.dbType()));
            col.setTsType(TypeMapper.toTsType(c.dbType()));
            String fieldName = NameConverter.toFieldName(c.name());
            col.setFieldName(fieldName);
            col.setFieldLabel(StringUtils.hasText(c.comment()) ? c.comment() : fieldName);
            col.setPrimaryKey(c.primaryKey());
            col.setNullable(c.nullable());
            col.setListVisible(!nonForm);
            col.setFormVisible(!nonForm && !c.primaryKey());
            col.setQueryEnabled(false);
            col.setQueryType("eq");
            col.setControlType(TypeMapper.toControlType(c.dbType(), c.name()));
            col.setSortOrder(order++);
            columns.add(col);
        }
        return columns;
    }

    private static String toDefaultPackageSegment(String moduleName) {
        return moduleName.toLowerCase().replace('-', '_');
    }

    @Override
    public PageR<GenTableResponse> pageTables(GenTableQueryRequest q) {
        Page<GenTableEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<GenTableEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(GenTableEntity::getTableName, q.keyword())
                    .or().like(GenTableEntity::getClassName, q.keyword()));
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(GenTableEntity::getStatus, q.status());
        }
        w.orderByDesc(GenTableEntity::getCreatedAt);
        Page<GenTableEntity> result = tableMapper.selectPage(page, w);
        return new PageR<>(
                result.getRecords().stream().map(GenTableResponse::summary).toList(),
                (int) result.getCurrent(), (int) result.getSize(), result.getTotal());
    }

    @Override
    public GenTableResponse getTable(String id) {
        GenTableEntity table = requireEntity(id);
        return GenTableResponse.of(table, columnsOf(id));
    }

    @Override
    @Transactional
    public GenTableResponse updateTable(String id, GenTableUpdateRequest req) {
        GenTableEntity table = requireEntity(id);
        // Name fields drive Java identifiers + on-disk paths, so a blank value is a
        // no-op (leave the field unchanged), never an overwrite-to-empty. Matches the
        // import path, which also treats blank as "use the derived default".
        if (StringUtils.hasText(req.className()))   table.setClassName(req.className());
        if (StringUtils.hasText(req.moduleName()))  table.setModuleName(req.moduleName());
        if (StringUtils.hasText(req.featureName())) table.setFeatureName(req.featureName());
        if (StringUtils.hasText(req.packageName())) table.setPackageName(req.packageName());
        if (req.author() != null)      table.setAuthor(req.author());
        if (req.status() != null)      table.setStatus(req.status());
        tableMapper.updateById(table);

        if (req.columns() != null && !req.columns().isEmpty()) {
            Map<String, GenColumnEntity> byName = columnsOf(id).stream()
                    .collect(Collectors.toMap(GenColumnEntity::getColumnName, Function.identity()));
            for (GenColumnConfigRequest cfg : req.columns()) {
                GenColumnEntity col = byName.get(cfg.columnName());
                if (col == null) continue; // ignore unknown columns
                if (cfg.fieldLabel() != null)      col.setFieldLabel(cfg.fieldLabel());
                if (cfg.listVisible() != null)     col.setListVisible(cfg.listVisible());
                if (cfg.formVisible() != null)     col.setFormVisible(cfg.formVisible());
                if (cfg.queryEnabled() != null)    col.setQueryEnabled(cfg.queryEnabled());
                if (cfg.queryType() != null)       col.setQueryType(cfg.queryType());
                if (cfg.controlType() != null)     col.setControlType(cfg.controlType());
                if (cfg.dictCode() != null)        col.setDictCode(cfg.dictCode());
                if (cfg.validationRules() != null) col.setValidationRules(cfg.validationRules());
                if (cfg.sortOrder() != null)       col.setSortOrder(cfg.sortOrder());
                columnMapper.updateById(col);
            }
        }
        return getTable(id);
    }

    @Override
    public GenTableEntity requireEntity(String id) {
        GenTableEntity e = tableMapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.GENERATOR_TABLE_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    public List<GenColumnEntity> columnsOf(String genTableId) {
        return columnMapper.selectList(Wrappers.<GenColumnEntity>lambdaQuery()
                .eq(GenColumnEntity::getGenTableId, genTableId)
                .orderByAsc(GenColumnEntity::getSortOrder));
    }

    private TableMeta readTableOr404(String tableName) {
        try {
            TableMeta meta = metadataReader.readTable(tableName);
            if (meta.columns().isEmpty()) {
                throw new BusinessException(ErrorCode.GENERATOR_PHYSICAL_TABLE_NOT_FOUND_404, tableName);
            }
            return meta;
        } catch (SQLException e) {
            throw new BusinessException(ErrorCode.GENERATOR_TABLE_METADATA_READ_FAILED_500, e.getMessage());
        }
    }
}
