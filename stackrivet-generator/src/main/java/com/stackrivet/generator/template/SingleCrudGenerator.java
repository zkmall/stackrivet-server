package com.stackrivet.generator.template;

import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Renders the {@code single-crud} backend file set for one imported table
 * Frontend, permission, manifest and AI-context artifacts
 * are appended by their respective generators; this class owns the backend +
 * its baseline test.
 */
@Component
public class SingleCrudGenerator {

    private static final String TPL = "single-crud/backend/";
    private static final String FE = "single-crud/frontend/";
    private static final String META = "single-crud/meta/";

    private final TemplateRenderer renderer;

    public SingleCrudGenerator(TemplateRenderer renderer) {
        this.renderer = renderer;
    }

    /** Full single-table file set: backend + frontend + permission/manifest/AI-context. */
    public List<GeneratedFile> generate(GenTableEntity table, List<GenColumnEntity> columns) {
        List<GeneratedFile> files = new ArrayList<>(generateBackend(table, columns));
        files.addAll(generateFrontend(table, columns));
        files.addAll(generateMeta(table, columns));
        return files;
    }

    /** Frontend file set: typed api client + paged list view + create/update drawer. */
    public List<GeneratedFile> generateFrontend(GenTableEntity table, List<GenColumnEntity> columns) {
        Map<String, Object> model = GenModelFactory.build(table, columns);
        String cn = (String) model.get("className");
        String module = (String) model.get("moduleName");
        String resource = (String) model.get("resourceName");
        String apiRoot = "frontend/src/api";
        String featureDir = "frontend/src/features/" + module;

        List<GeneratedFile> files = new ArrayList<>();
        files.add(file(FE + "api.ts.ftl", model, apiRoot + "/" + resource + ".api.ts", "frontend"));
        files.add(file(FE + "ListView.vue.ftl", model, featureDir + "/" + cn + "List.vue", "frontend"));
        files.add(file(FE + "FormDrawer.vue.ftl", model, featureDir + "/" + cn + "FormDrawer.vue", "frontend"));
        return files;
    }

    /** Permission SQL seed + module manifest + AI-context doc. */
    public List<GeneratedFile> generateMeta(GenTableEntity table, List<GenColumnEntity> columns) {
        Map<String, Object> model = GenModelFactory.build(table, columns);
        String module = (String) model.get("moduleName");
        List<GeneratedFile> files = new ArrayList<>();
        files.add(file(META + "module.manifest.json.ftl", model, "module.manifest.json", "manifest"));
        files.add(file(META + "ai-context.md.ftl", model, "docs/ai/modules/" + module + ".md", "ai_rule"));
        files.add(file(META + "permissions.sql.ftl", model, "db/migration/" + module + "__permissions.sql", "migration"));
        return files;
    }

    public List<GeneratedFile> generateBackend(GenTableEntity table, List<GenColumnEntity> columns) {
        Map<String, Object> model = GenModelFactory.build(table, columns);
        String cn = (String) model.get("className");
        String pkgDir = ((String) model.get("packageName")).replace('.', '/');
        String javaRoot = "src/main/java/" + pkgDir;
        String testRoot = "src/test/java/" + pkgDir;

        List<GeneratedFile> files = new ArrayList<>();
        files.add(file(TPL + "Entity.java.ftl", model, javaRoot + "/entity/" + cn + "Entity.java", "backend"));
        files.add(file(TPL + "Mapper.java.ftl", model, javaRoot + "/mapper/" + cn + "Mapper.java", "backend"));
        files.add(file(TPL + "Service.java.ftl", model, javaRoot + "/service/" + cn + "Service.java", "backend"));
        files.add(file(TPL + "ServiceImpl.java.ftl", model, javaRoot + "/service/impl/" + cn + "ServiceImpl.java", "backend"));
        files.add(file(TPL + "Controller.java.ftl", model, javaRoot + "/controller/" + cn + "Controller.java", "backend"));
        files.add(file(TPL + "CreateRequest.java.ftl", model, javaRoot + "/dto/" + cn + "CreateRequest.java", "backend"));
        files.add(file(TPL + "UpdateRequest.java.ftl", model, javaRoot + "/dto/" + cn + "UpdateRequest.java", "backend"));
        files.add(file(TPL + "QueryRequest.java.ftl", model, javaRoot + "/dto/" + cn + "QueryRequest.java", "backend"));
        files.add(file(TPL + "Response.java.ftl", model, javaRoot + "/vo/" + cn + "Response.java", "backend"));
        files.add(file(TPL + "ServiceTest.java.ftl", model, testRoot + "/service/" + cn + "ServiceTest.java", "test"));
        return files;
    }

    private GeneratedFile file(String templatePath, Map<String, Object> model, String outPath, String type) {
        return new GeneratedFile(outPath, type, renderer.render(templatePath, model));
    }
}
