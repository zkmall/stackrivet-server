package com.stackrivet.generator.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.common.web.PageR;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenFileEntity;
import com.stackrivet.generator.entity.GenHistoryEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.generation.GenerationOutput;
import com.stackrivet.generator.generation.Sha256;
import com.stackrivet.generator.mapper.GenFileMapper;
import com.stackrivet.generator.mapper.GenHistoryMapper;
import com.stackrivet.generator.mapper.GenTableMapper;
import com.stackrivet.generator.service.GenTableService;
import com.stackrivet.generator.service.GenerationService;
import com.stackrivet.generator.template.GeneratedFile;
import com.stackrivet.generator.template.SingleCrudGenerator;
import com.stackrivet.generator.vo.GenApplyResultResponse;
import com.stackrivet.generator.vo.GenHistoryResponse;
import com.stackrivet.generator.vo.GenPreviewResponse;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GenerationServiceImpl implements GenerationService {

    private final GenTableService genTableService;
    private final SingleCrudGenerator generator;
    private final GenerationOutput output;
    private final GenFileMapper fileMapper;
    private final GenHistoryMapper historyMapper;
    private final GenTableMapper tableMapper;
    private final IdGenerator idGenerator;

    public GenerationServiceImpl(GenTableService genTableService,
                                 SingleCrudGenerator generator,
                                 GenerationOutput output,
                                 GenFileMapper fileMapper,
                                 GenHistoryMapper historyMapper,
                                 GenTableMapper tableMapper,
                                 IdGenerator idGenerator) {
        this.genTableService = genTableService;
        this.generator = generator;
        this.output = output;
        this.fileMapper = fileMapper;
        this.historyMapper = historyMapper;
        this.tableMapper = tableMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional
    public List<GenPreviewResponse> preview(String genTableId) {
        List<GeneratedFile> files = renderAll(genTableId);
        List<GenPreviewResponse> previews = new ArrayList<>(files.size());
        for (GeneratedFile f : files) {
            previews.add(new GenPreviewResponse(f.path(), f.fileType(), classify(genTableId, f)));
        }
        recordHistory(genTableId, "preview", files.size());
        return previews;
    }

    /**
     * Apply is intentionally NOT {@code @Transactional}: the filesystem is a
     * non-transactional resource, so interleaving {@code output.write(...)} with
     * rollback-able DB work risked leaving disk and {@code sr_gen_file} diverged if
     * the transaction rolled back after a write. Instead all files are written first,
     * then the records are persisted. A failure mid-way is recoverable because
     * {@code classify(...)} is content-hash based, so a re-apply is idempotent.
     */
    @Override
    public GenApplyResultResponse apply(String genTableId, boolean overwrite) {
        String tenant = TenantContext.required();
        List<GeneratedFile> files = renderAll(genTableId);
        List<GenPreviewResponse> results = new ArrayList<>(files.size());
        List<GeneratedFile> toApply = new ArrayList<>(files.size());
        int skipped = 0;
        for (GeneratedFile f : files) {
            String status = classify(genTableId, f);
            if (GenPreviewResponse.SKIP.equals(status) && !overwrite) {
                skipped++;
                results.add(new GenPreviewResponse(f.path(), f.fileType(), GenPreviewResponse.SKIP));
                continue;
            }
            toApply.add(f);
            results.add(new GenPreviewResponse(f.path(), f.fileType(),
                    GenPreviewResponse.SKIP.equals(status) ? GenPreviewResponse.OVERWRITE : status));
        }
        // 1) filesystem writes (outside any DB transaction)
        for (GeneratedFile f : toApply) {
            output.write(f.path(), f.content());
        }
        // 2) persist records + history (DB)
        for (GeneratedFile f : toApply) {
            upsertFile(genTableId, tenant, f);
        }
        recordHistory(genTableId, "apply", toApply.size());
        markGenerated(genTableId);
        return new GenApplyResultResponse(toApply.size(), skipped, results);
    }

    @Override
    public PageR<GenHistoryResponse> history(String genTableId, int page, int pageSize) {
        int p = page < 1 ? 1 : page;
        int size = pageSize < 1 ? 20 : Math.min(pageSize, 200);
        Page<GenHistoryEntity> pg = new Page<>(p, size);
        LambdaQueryWrapper<GenHistoryEntity> w = Wrappers.<GenHistoryEntity>lambdaQuery()
                .eq(GenHistoryEntity::getGenTableId, genTableId)
                .orderByDesc(GenHistoryEntity::getCreatedAt);
        Page<GenHistoryEntity> result = historyMapper.selectPage(pg, w);
        return new PageR<>(result.getRecords().stream().map(GenHistoryResponse::from).toList(),
                (int) result.getCurrent(), (int) result.getSize(), result.getTotal());
    }

    @Override
    public List<String> templates() {
        return List.of("single-crud");
    }

    // --- internals ---

    private List<GeneratedFile> renderAll(String genTableId) {
        GenTableEntity table = genTableService.requireEntity(genTableId);
        List<GenColumnEntity> columns = genTableService.columnsOf(genTableId);
        return generator.generate(table, columns);
    }

    /** CREATE = no file on disk · OVERWRITE = on disk == render or last-generated · SKIP = user-modified. */
    String classify(String genTableId, GeneratedFile f) {
        Optional<String> diskHash = output.currentHash(f.path());
        if (diskHash.isEmpty()) {
            return GenPreviewResponse.CREATE;
        }
        // Disk already holds exactly what THIS run would render — safe to (re)apply.
        // This also recovers a partial apply: apply() writes files first, then the DB
        // records; if the DB write fails, the orphaned file still matches the render,
        // so it is OVERWRITE — without this it had no sr_gen_file record and was
        // mis-classified as a user edit (SKIP), silently stranding the partial apply.
        if (Sha256.of(f.content()).equals(diskHash.get())) {
            return GenPreviewResponse.OVERWRITE;
        }
        GenFileEntity rec = fileMapper.selectOne(Wrappers.<GenFileEntity>lambdaQuery()
                .eq(GenFileEntity::getGenTableId, genTableId)
                .eq(GenFileEntity::getFilePath, f.path()));
        if (rec != null && diskHash.get().equals(rec.getContentHash())) {
            return GenPreviewResponse.OVERWRITE;
        }
        return GenPreviewResponse.SKIP;
    }

    private void upsertFile(String genTableId, String tenant, GeneratedFile f) {
        GenFileEntity rec = findFile(genTableId, f.path());
        if (rec == null) {
            GenFileEntity created = new GenFileEntity();
            created.setId(idGenerator.newId("F"));
            created.setTenantId(tenant);
            created.setGenTableId(genTableId);
            created.setFilePath(f.path());
            stampFile(created, f);
            try {
                fileMapper.insert(created);
                return;
            } catch (DuplicateKeyException concurrentApply) {
                // Lost the insert race to a concurrent apply of the same
                // (gen_table_id, file_path): re-read and fall through to update so the
                // run converges (a true upsert) instead of failing on
                // uk_gen_file_table_path after the file was already written to disk.
                rec = findFile(genTableId, f.path());
                if (rec == null) {
                    throw concurrentApply;
                }
            }
        }
        stampFile(rec, f);
        fileMapper.updateById(rec);
    }

    private GenFileEntity findFile(String genTableId, String filePath) {
        return fileMapper.selectOne(Wrappers.<GenFileEntity>lambdaQuery()
                .eq(GenFileEntity::getGenTableId, genTableId)
                .eq(GenFileEntity::getFilePath, filePath));
    }

    private static void stampFile(GenFileEntity rec, GeneratedFile f) {
        rec.setFileType(f.fileType());
        rec.setContentHash(Sha256.of(f.content()));
        rec.setTemplateVersion(com.stackrivet.generator.template.GenModelFactory.TEMPLATE_VERSION);
        rec.setLastGeneratedAt(LocalDateTime.now());
    }

    private void recordHistory(String genTableId, String action, int fileCount) {
        GenHistoryEntity h = new GenHistoryEntity();
        h.setId(idGenerator.newId("H"));
        h.setTenantId(TenantContext.required());
        h.setGenTableId(genTableId);
        h.setAction(action);
        h.setOperatorId(currentUserId());
        h.setFileCount(fileCount);
        historyMapper.insert(h);
    }

    private void markGenerated(String genTableId) {
        GenTableEntity t = tableMapper.selectById(genTableId);
        if (t != null && !"generated".equals(t.getStatus())) {
            t.setStatus("generated");
            tableMapper.updateById(t);
        }
    }

    private String currentUserId() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof AuthenticatedUserPrincipal p) {
            return p.userId();
        }
        return null;
    }
}
