package com.stackrivet.generator.template;

import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the single-crud backend set for a fixture table and asserts the
 * CG-FR §3.7 template-safety invariants (every controller method @PreAuthorize,
 * no Controller→Mapper import, layered output, DTO/VO distinct from Entity).
 * This is the snapshot/guard test for the generator's core.
 */
@DisplayName("SingleCrudGenerator · backend render + safety invariants (§3.7)")
class SingleCrudGeneratorTest {

    private final SingleCrudGenerator generator =
            new SingleCrudGenerator(new FreemarkerTemplateRenderer());

    private GenTableEntity fixtureTable() {
        GenTableEntity t = new GenTableEntity();
        t.setId("G1");
        t.setTenantId("default");
        t.setTableName("biz_order");
        t.setTableComment("Orders");
        t.setClassName("Order");
        t.setModuleName("order");
        t.setFeatureName("order");
        t.setPackageName("com.stackrivet.order");
        t.setTemplateType("single");
        t.setAuthor("tester");
        t.setStatus("draft");
        return t;
    }

    private GenColumnEntity col(String name, String dbType, String java, String ts, String control,
                                boolean pk, boolean list, boolean form, boolean query, String queryType, int order) {
        GenColumnEntity c = new GenColumnEntity();
        c.setColumnName(name);
        c.setColumnType(dbType);
        c.setJavaType(java);
        c.setTsType(ts);
        c.setFieldName(name.contains("_")
                ? toCamel(name) : name);
        c.setFieldLabel(name);
        c.setControlType(control);
        c.setPrimaryKey(pk);
        c.setNullable(!pk);
        c.setListVisible(list);
        c.setFormVisible(form);
        c.setQueryEnabled(query);
        c.setQueryType(queryType);
        c.setSortOrder(order);
        return c;
    }

    private static String toCamel(String snake) {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (char ch : snake.toCharArray()) {
            if (ch == '_') { up = true; }
            else { sb.append(up ? Character.toUpperCase(ch) : ch); up = false; }
        }
        return sb.toString();
    }

    private List<GenColumnEntity> fixtureColumns() {
        List<GenColumnEntity> cols = new ArrayList<>();
        cols.add(col("id", "varchar", "String", "string", "input", true, false, false, false, "eq", 0));
        cols.add(col("tenant_id", "varchar", "String", "string", "input", false, false, false, false, "eq", 1));
        cols.add(col("title", "varchar", "String", "string", "input", false, true, true, true, "like", 2));
        cols.add(col("amount", "decimal", "BigDecimal", "string", "number", false, true, true, false, "eq", 3));
        cols.add(col("created_at", "datetime", "LocalDateTime", "string", "datetime", false, false, false, false, "eq", 4));
        cols.add(col("deleted", "tinyint(1)", "Boolean", "boolean", "switch", false, false, false, false, "eq", 5));
        return cols;
    }

    @Test
    @DisplayName("renders the 10-file backend set, all non-empty, at expected paths")
    void rendersFullBackendSet() {
        List<GeneratedFile> files = generator.generateBackend(fixtureTable(), fixtureColumns());
        assertThat(files).hasSize(10);
        assertThat(files).allSatisfy(f -> assertThat(f.content()).isNotBlank());

        Map<String, String> byPath = files.stream()
                .collect(Collectors.toMap(GeneratedFile::path, GeneratedFile::content));
        assertThat(byPath).containsKeys(
                "src/main/java/com/stackrivet/order/entity/OrderEntity.java",
                "src/main/java/com/stackrivet/order/controller/OrderController.java",
                "src/main/java/com/stackrivet/order/service/impl/OrderServiceImpl.java",
                "src/main/java/com/stackrivet/order/vo/OrderResponse.java",
                "src/test/java/com/stackrivet/order/service/OrderServiceTest.java");
    }

    @Test
    @DisplayName("§3.7: every controller method declares @PreAuthorize and no Mapper is imported")
    void controllerSafetyInvariants() {
        String controller = contentOf("OrderController.java");
        // 5 HTTP methods (list, get, create, update, delete) -> 5 @PreAuthorize annotations
        long preAuth = controller.lines().filter(l -> l.contains("@PreAuthorize")).count();
        assertThat(preAuth).isEqualTo(5);
        assertThat(controller).doesNotContain(".mapper.");          // Controller never imports a Mapper
        assertThat(controller).contains("/api/v1/orders");   // collection path is pluralized
        assertThat(controller).contains("hasAuthority('order:order:list')");
    }

    @Test
    @DisplayName("entity carries MP annotations incl. audit fill + soft-delete")
    void entityAnnotations() {
        String entity = contentOf("OrderEntity.java");
        assertThat(entity).contains("@TableName(\"biz_order\")");
        assertThat(entity).contains("@TableId(value = \"id\"");
        assertThat(entity).contains("@TableField(value = \"created_at\", fill = FieldFill.INSERT)");
        assertThat(entity).contains("@TableLogic");
        assertThat(entity).contains("import java.math.BigDecimal;");
        assertThat(entity).contains("import java.time.LocalDateTime;");
        // §4.8 No-Lombok: entities ship explicit accessors, never @Data / lombok magic.
        assertThat(entity).doesNotContain("lombok").doesNotContain("@Data");
        assertThat(entity).contains("public String getId()");
    }

    @Test
    @DisplayName("service impl stamps tenant + uses contract id; response is a distinct record")
    void serviceAndResponse() {
        String impl = contentOf("OrderServiceImpl.java");
        assertThat(impl).contains("implements OrderService");
        assertThat(impl).contains("TenantContext.required()");      // tenant_id present in fixture
        assertThat(impl).contains("idGenerator.newId(\"O\")");
        assertThat(impl).contains("w.like(OrderEntity::getTitle");  // query column 'title' is 'like'
        // not-found throws via the ErrorCode registry (localizable), not a legacy string literal
        assertThat(impl).contains("new BusinessException(ErrorCode.GENERATED_ENTITY_NOT_FOUND_404, \"Order\", id)");
        assertThat(impl).doesNotContain("\"ORDER_NOT_FOUND_404\"");  // no legacy per-entity string code

        String response = contentOf("OrderResponse.java");
        assertThat(response).contains("public record OrderResponse(");
        assertThat(response).contains("from(OrderEntity");
    }

    @Test
    @DisplayName("DTO imports are subset-scoped — a non-form BigDecimal isn't imported by CreateRequest")
    void dtoImportsSubsetScoped() {
        // amount is BigDecimal but neither form-visible nor query-enabled.
        List<GenColumnEntity> cols = new ArrayList<>();
        cols.add(col("id", "varchar", "String", "string", "input", true, false, false, false, "eq", 0));
        cols.add(col("title", "varchar", "String", "string", "input", false, true, true, false, "eq", 1));
        cols.add(col("amount", "decimal", "BigDecimal", "string", "number", false, true, false, false, "eq", 2));
        List<GeneratedFile> files = generator.generateBackend(fixtureTable(), cols);
        String create = files.stream().filter(f -> f.path().endsWith("OrderCreateRequest.java")).findFirst().orElseThrow().content();
        String response = files.stream().filter(f -> f.path().endsWith("OrderResponse.java")).findFirst().orElseThrow().content();
        // CreateRequest only sees form fields (id/amount excluded) -> no BigDecimal import.
        assertThat(create).doesNotContain("import java.math.BigDecimal;");
        // Response sees every column -> keeps the BigDecimal import.
        assertThat(response).contains("import java.math.BigDecimal;");
    }

    @Test
    @DisplayName("generate adds manifest + AI-context + permission seed")
    void metaArtifacts() {
        List<GeneratedFile> all = generator.generate(fixtureTable(), fixtureColumns());
        assertThat(all).hasSize(16); // 10 backend + 3 frontend + 3 meta

        String manifest = metaContent(all, "module.manifest.json");
        assertThat(manifest).contains("\"order:order:list\"").contains("\"order:order:delete\"");
        assertThat(manifest).contains("\"table\": \"biz_order\"");

        String ai = metaContent(all, "docs/ai/modules/order.md");
        assertThat(ai).contains("Forbidden").contains("order:order:create").contains("Do **not** return");

        String sql = metaContent(all, "db/migration/order__permissions.sql");
        assertThat(sql).contains("INSERT INTO sr_sys_menu");
        assertThat(sql).contains("'MGEN_ORDER'");
        assertThat(sql).contains("'order:order:create'");
        assertThat(sql).contains("SELECT 'R000000001', id FROM sr_sys_menu WHERE id LIKE 'MGEN_ORDER%'");
    }

    @Test
    @DisplayName("frontend: typed api + list view + form drawer, StackRivet tokens (no raw hex), paged")
    void frontendArtifacts() {
        List<GeneratedFile> fe = generator.generateFrontend(fixtureTable(), fixtureColumns());
        assertThat(fe).extracting(GeneratedFile::path).containsExactly(
                "frontend/src/api/order.api.ts",
                "frontend/src/features/order/OrderList.vue",
                "frontend/src/features/order/OrderFormDrawer.vue");

        String api = fe.get(0).content();
        assertThat(api).contains("export function listOrder(").contains("export function createOrder(")
                .contains("export function deleteOrder(").contains("export interface OrderVo");
        assertThat(api).contains("const BASE = \"/orders\";");

        String list = fe.get(1).content();
        assertThat(list).contains("<el-table").contains("<el-pagination");
        assertThat(list).contains("useAuthStore").contains("v-if=\"can(");   // real perm-gate, not v-permission
        assertThat(list).contains("@use \"@/styles/tokens.scss\"");          // design tokens, not ad-hoc styling
        assertThat(list).contains("class-name=\"sr-tabular\"");              // numeric column → defined utility class
        assertThat(list).doesNotContainPattern("#[0-9a-fA-F]{6}");           // no raw hex — themed via global tokens

        String form = fe.get(2).content();
        assertThat(form).contains("<el-drawer").contains("<el-form").contains("createOrder").contains("updateOrder");
        assertThat(form).doesNotContainPattern("#[0-9a-fA-F]{6}");
        // vue-tsc gate regressions (found by typechecking the generated module in admin-ui):
        // 1) BigDecimal is string-typed -> a text input, NOT el-input-number (which only accepts number).
        assertThat(form).contains("v-model=\"form.amount\" inputmode=\"decimal\"");
        // 2) Payload form fields are optional (no `| null`) so el-switch / el-input-number v-model accept them.
        assertThat(api).contains("amount?: string;").doesNotContain("amount?: string | null;");
        // 3) form state resets to undefined, not null (EP controls reject a null v-model).
        assertThat(form).contains("form.amount = undefined;");
        // 4) submit self-closes the drawer (calls close() after emit("saved")), not relying solely on the parent.
        assertThat(form).containsSubsequence("emit(\"saved\");", "close();", "function close()");
    }

    @Test
    @DisplayName("§4.9 reuse: QueryRequest implements PageQuery; controller maps via PageR.of (no copy-pasted clamp/loop)")
    void paginationUsesSharedAbstractions() {
        String query = contentOf("OrderQueryRequest.java");
        assertThat(query).contains("implements PageQuery");
        assertThat(query).doesNotContain("normalizedPageSize");  // 200-cap lives in PageQuery, not per-DTO copy
        String controller = contentOf("OrderController.java");
        assertThat(controller).contains("PageR.of(");            // page→response via shared factory
        assertThat(controller).doesNotContain("new PageR<>");    // no hand-rolled getRecords().stream().map(...)
        assertThat(controller).doesNotContain(".entity.");       // controller no longer names the Entity type
    }

    private String metaContent(List<GeneratedFile> files, String path) {
        return files.stream().filter(f -> f.path().equals(path))
                .map(GeneratedFile::content).findFirst().orElseThrow();
    }

    private String contentOf(String fileSuffix) {
        return generator.generateBackend(fixtureTable(), fixtureColumns()).stream()
                .filter(f -> f.path().endsWith(fileSuffix))
                .map(GeneratedFile::content)
                .findFirst().orElseThrow();
    }
}
