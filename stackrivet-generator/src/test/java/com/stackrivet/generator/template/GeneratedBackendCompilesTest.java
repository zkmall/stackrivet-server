package com.stackrivet.generator.template;

import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "generated backend compiles" — the acceptance check the snapshot
 * test could not give. Renders the single-crud backend for a fixture table,
 * writes the .java files to a temp dir, and invokes the in-process Java compiler
 * against this module's full test classpath (which carries common + MyBatis-Plus
 * + Spring Web/Security + springdoc + jakarta.validation). Asserts zero errors.
 */
@DisplayName("Generated backend compiles")
class GeneratedBackendCompilesTest {

    private final SingleCrudGenerator generator =
            new SingleCrudGenerator(new FreemarkerTemplateRenderer());

    private GenColumnEntity col(String name, String dbType, String java, String ts, String control,
                                boolean pk, boolean list, boolean form, boolean query, String qt, int order) {
        GenColumnEntity c = new GenColumnEntity();
        c.setColumnName(name); c.setColumnType(dbType); c.setJavaType(java); c.setTsType(ts);
        c.setFieldName(toCamel(name)); c.setFieldLabel(name); c.setControlType(control);
        c.setPrimaryKey(pk); c.setNullable(!pk); c.setListVisible(list); c.setFormVisible(form);
        c.setQueryEnabled(query); c.setQueryType(qt); c.setSortOrder(order);
        return c;
    }

    private static String toCamel(String s) {
        StringBuilder b = new StringBuilder(); boolean up = false;
        for (char ch : s.toCharArray()) { if (ch == '_') up = true; else { b.append(up ? Character.toUpperCase(ch) : ch); up = false; } }
        return b.toString();
    }

    private GenTableEntity table() {
        GenTableEntity t = new GenTableEntity();
        t.setId("G1"); t.setTenantId("default"); t.setTableName("biz_ticket"); t.setTableComment("Tickets");
        t.setClassName("Ticket"); t.setModuleName("ticket"); t.setFeatureName("ticket");
        t.setPackageName("com.stackrivet.ticket"); t.setTemplateType("single"); t.setStatus("draft");
        return t;
    }

    private List<GenColumnEntity> columns() {
        List<GenColumnEntity> cols = new java.util.ArrayList<>(List.of(
                col("id", "varchar", "String", "string", "input", true, false, false, false, "eq", 0),
                col("tenant_id", "varchar", "String", "string", "input", false, false, false, false, "eq", 1),
                col("title", "varchar", "String", "string", "input", false, true, true, true, "like", 2),
                col("amount", "decimal", "BigDecimal", "string", "number", false, true, true, false, "eq", 3),
                col("priority", "int", "Integer", "number", "number", false, true, true, true, "eq", 4),
                col("urgent", "tinyint(1)", "Boolean", "boolean", "switch", false, true, true, false, "eq", 5),
                col("due_on", "date", "LocalDate", "string", "date", false, true, true, false, "eq", 6),
                col("created_at", "datetime", "LocalDateTime", "string", "datetime", false, false, false, false, "eq", 7),
                col("deleted", "tinyint(1)", "Boolean", "boolean", "switch", false, false, false, false, "eq", 8)));
        // Mark two form columns NOT NULL so the generated CreateRequest carries @NotBlank/@NotNull
        // (constraint branch added by the 2026-06-02 audit fix), then compiled by javac below.
        cols.get(2).setNullable(false); // title    → @NotBlank (String)
        cols.get(4).setNullable(false); // priority → @NotNull (Integer)
        return cols;
    }

    @Test
    @DisplayName("the rendered Entity/Mapper/Service/Controller/DTO/VO compile with javac")
    void generatedBackendCompiles() throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        org.junit.jupiter.api.Assertions.assertNotNull(compiler,
                "JDK compiler must be present (run on a JDK, not a JRE)");

        Path srcDir = Files.createTempDirectory("gen-compile-src");
        Path outDir = Files.createTempDirectory("gen-compile-out");

        List<File> javaFiles = new ArrayList<>();
        for (GeneratedFile f : generator.generateBackend(table(), columns())) {
            if (!f.path().endsWith(".java")) continue;
            // flatten the package path under srcDir; FQN imports resolve at compile time
            Path file = srcDir.resolve(f.path().substring(f.path().lastIndexOf('/') + 1));
            Files.writeString(file, f.content());
            javaFiles.add(file.toFile());
        }
        // 9 main backend files + 1 generated test = 10
        org.junit.jupiter.api.Assertions.assertEquals(10, javaFiles.size(), "expected 10 .java files");

        StandardJavaFileManager fm = compiler.getStandardFileManager(null, null, null);
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        List<String> options = List.of(
                "-classpath", System.getProperty("java.class.path"),
                "-d", outDir.toString());
        StringWriter err = new StringWriter();

        boolean ok = compiler.getTask(err, fm, diagnostics,
                options, null, fm.getJavaFileObjectsFromFiles(javaFiles)).call();
        fm.close();

        String errors = diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(Object::toString)
                .collect(Collectors.joining("\n"));

        org.junit.jupiter.api.Assertions.assertTrue(ok && errors.isEmpty(),
                "generated backend must compile; javac errors:\n" + errors + "\n" + err);
    }

    @Test
    @DisplayName("Response excludes internal columns; CreateRequest enforces non-null constraints")
    void generatedDtosAreProductionGrade() {
        java.util.Map<String, String> byName = new java.util.HashMap<>();
        for (GeneratedFile f : generator.generateBackend(table(), columns())) {
            byName.put(f.path().substring(f.path().lastIndexOf('/') + 1), f.content());
        }

        String response = byName.get("TicketResponse.java");
        org.junit.jupiter.api.Assertions.assertNotNull(response, "TicketResponse.java must be generated");
        // Internal infrastructure columns must never be serialized into the API response.
        org.junit.jupiter.api.Assertions.assertFalse(response.contains("getTenantId()"),
                "Response must not expose tenant_id:\n" + response);
        org.junit.jupiter.api.Assertions.assertFalse(response.contains("getDeleted()"),
                "Response must not expose the soft-delete flag:\n" + response);
        org.junit.jupiter.api.Assertions.assertTrue(response.contains("getTitle()"),
                "Response must still expose business columns:\n" + response);

        String create = byName.get("TicketCreateRequest.java");
        org.junit.jupiter.api.Assertions.assertNotNull(create, "TicketCreateRequest.java must be generated");
        // Non-nullable form columns must carry bean-validation so the controller @Valid is real.
        org.junit.jupiter.api.Assertions.assertTrue(create.contains("import jakarta.validation.constraints.NotBlank;"),
                "validation imports must be present:\n" + create);
        org.junit.jupiter.api.Assertions.assertTrue(create.contains("@NotBlank String title"),
                "non-null String column must be @NotBlank:\n" + create);
        org.junit.jupiter.api.Assertions.assertTrue(create.contains("@NotNull Integer priority"),
                "non-null non-String column must be @NotNull:\n" + create);
    }
}
