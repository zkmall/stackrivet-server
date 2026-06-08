package com.stackrivet.app;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.generator.dto.GenTableImportRequest;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.mapper.GenColumnMapper;
import com.stackrivet.generator.service.GenTableService;
import com.stackrivet.generator.vo.GenTableResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Closes add-code-generator-mvp 10.3: import a real physical table on both
 * MySQL 8.4 and PostgreSQL 18.4 and assert the generator writes an identical,
 * dialect-neutral {@code sr_gen_column} projection.
 *
 * <p>The raw {@code column_type} differs by vendor on purpose (VARCHAR vs
 * varchar, TINYINT(1) vs bool, INT vs int4, …). What MUST match is everything
 * {@code TypeMapper}/{@code NameConverter} normalize: java type, ts type,
 * control type, primary-key/nullable flags, field name, visibility and order.
 * Each profile run asserts its projection equals the committed golden
 * ({@code gen-column-biz_ticket.golden.txt}); when both engines pass, they agree.
 *
 * <p>Dormant unless {@code -Dstackrivet.it.enabled=true}. The CI matrix passes
 * {@code -Dstackrivet.it.profile=ci-mysql} / {@code ci-postgres}.
 * <pre>
 *   mvn -pl stackrivet-app -am verify \
 *     -Dstackrivet.it.enabled=true -Dstackrivet.it.profile=ci-mysql \
 *     -DSTACKRIVET_DB_HOST=127.0.0.1 -Dit.test=GeneratorCrossDbConsistencyIT
 * </pre>
 * Pass {@code -Dgen.golden.write=true} once to (re)generate the golden from a run.
 *
 * <p>Owned by {@code openspec/changes/add-code-generator-mvp/} (task 10.3).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class GeneratorCrossDbConsistencyIT {

    private static final String GOLDEN_RESOURCE = "/gen-column-biz_ticket.golden.txt";
    private static final Path GOLDEN_SOURCE =
            Path.of("src/test/resources/gen-column-biz_ticket.golden.txt");

    @Autowired GenTableService genTableService;
    @Autowired GenColumnMapper columnMapper;
    @Value("${stackrivet.db.vendor:unknown}") String vendor;

    @BeforeEach void setTenant() { TenantContext.set("default"); }
    @AfterEach void clearTenant() { TenantContext.clear(); }

    @Test
    void sr_gen_column_is_identical_across_dialects() throws Exception {
        // Import a real physical table (created by Flyway V20260601_011 on both engines).
        GenTableResponse table = genTableService.importTable(new GenTableImportRequest(
                "biz_ticket", "biz_", null, null, "crossdb-it", true));

        List<GenColumnEntity> cols = columnMapper.selectList(Wrappers.<GenColumnEntity>lambdaQuery()
                .eq(GenColumnEntity::getGenTableId, table.id())
                .orderByAsc(GenColumnEntity::getSortOrder));

        // Sanity: the import really hit the live DB.
        assertFalse(cols.isEmpty(), "no sr_gen_column rows imported for biz_ticket on " + vendor);
        assertTrue(cols.stream().anyMatch(
                        c -> "id".equals(c.getColumnName()) && Boolean.TRUE.equals(c.getPrimaryKey())),
                "id should be imported as the primary key on " + vendor);
        cols.forEach(c -> {
            assertNotNull(c.getJavaType(), "javaType null for " + c.getColumnName() + " on " + vendor);
            assertNotNull(c.getTsType(), "tsType null for " + c.getColumnName() + " on " + vendor);
            assertNotNull(c.getControlType(), "controlType null for " + c.getColumnName() + " on " + vendor);
        });

        // Dialect-neutral projection (excludes raw column_type, ids, tenant, audit).
        String projection = cols.stream()
                .map(c -> String.join("|",
                        String.valueOf(c.getSortOrder()),
                        c.getColumnName(),
                        c.getJavaType(),
                        c.getTsType(),
                        c.getFieldName(),
                        String.valueOf(c.getPrimaryKey()),
                        String.valueOf(c.getNullable()),
                        c.getControlType(),
                        String.valueOf(c.getListVisible()),
                        String.valueOf(c.getFormVisible())))
                .collect(Collectors.joining("\n")) + "\n";

        // Always drop a per-vendor artifact so a human can diff the two runs.
        Path actual = Path.of("target", "gen-cross-db-" + vendor + ".txt");
        Files.createDirectories(actual.getParent());
        Files.writeString(actual, projection);

        if (Boolean.getBoolean("gen.golden.write")) {
            Files.createDirectories(GOLDEN_SOURCE.getParent());
            Files.writeString(GOLDEN_SOURCE, projection);
            System.out.println("[gen-crossdb] wrote golden from vendor=" + vendor
                    + " -> " + GOLDEN_SOURCE.toAbsolutePath());
            return;
        }

        String golden;
        try (InputStream in = getClass().getResourceAsStream(GOLDEN_RESOURCE)) {
            assertNotNull(in, "missing golden resource " + GOLDEN_RESOURCE
                    + " — generate it once with -Dgen.golden.write=true");
            golden = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertEquals(golden, projection,
                "biz_ticket sr_gen_column projection on " + vendor
                        + " drifted from the golden — the generator is not dialect-neutral");
    }
}
