package com.stackrivet.generator.template;

import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.support.NameConverter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Builds the (plain-Map) template model from a {@code sr_gen_table} + its columns.
 * A Map model avoids Freemarker's bean-introspection of Java records and keeps
 * templates terse ({@code ${className}}, {@code <#list columns as c>${c.fieldName}}).
 */
public final class GenModelFactory {

    /** single-crud template set version (recorded on every generated file, §3.8). */
    public static final String TEMPLATE_VERSION = "1.0.0";

    private GenModelFactory() {}

    public static Map<String, Object> build(GenTableEntity t, List<GenColumnEntity> columns) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("className", t.getClassName());
        m.put("instanceName", NameConverter.decapitalize(t.getClassName()));
        m.put("moduleName", t.getModuleName());
        m.put("featureName", t.getFeatureName());
        m.put("packageName", t.getPackageName());
        m.put("tableName", t.getTableName());
        m.put("tableComment", t.getTableComment() == null ? t.getClassName() : t.getTableComment());
        m.put("author", t.getAuthor() == null ? "StackRivet Generator" : t.getAuthor());
        // resourceName = singular kebab (file / feature / CSS names);
        // resourcePath = plural collection noun for the REST URL.
        String resourceName = NameConverter.classToKebab(t.getClassName());
        m.put("resourceName", resourceName);
        m.put("resourcePath", NameConverter.pluralize(resourceName));
        m.put("templateVersion", TEMPLATE_VERSION);

        List<Map<String, Object>> cols = new ArrayList<>();
        List<Map<String, Object>> formCols = new ArrayList<>();
        List<Map<String, Object>> listCols = new ArrayList<>();
        List<Map<String, Object>> queryCols = new ArrayList<>();
        TreeSet<String> javaImports = new TreeSet<>();
        Map<String, Object> idColumn = null;

        for (GenColumnEntity c : columns) {
            Map<String, Object> cm = new LinkedHashMap<>();
            String field = c.getFieldName();
            cm.put("columnName", c.getColumnName());
            cm.put("fieldName", field);
            cm.put("capField", capitalize(field));
            cm.put("javaType", c.getJavaType());
            cm.put("tsType", c.getTsType());
            cm.put("fieldLabel", c.getFieldLabel() == null ? field : c.getFieldLabel());
            cm.put("controlType", c.getControlType() == null ? "input" : c.getControlType());
            cm.put("primaryKey", bool(c.getPrimaryKey()));
            cm.put("nullable", bool(c.getNullable()));
            cm.put("listVisible", bool(c.getListVisible()));
            cm.put("formVisible", bool(c.getFormVisible()));
            cm.put("queryEnabled", bool(c.getQueryEnabled()));
            cm.put("queryType", c.getQueryType() == null ? "eq" : c.getQueryType());
            cm.put("dictCode", c.getDictCode());
            addImport(javaImports, c.getJavaType());
            cols.add(cm);
            if (bool(c.getListVisible())) listCols.add(cm);
            if (bool(c.getFormVisible())) formCols.add(cm);
            if (bool(c.getQueryEnabled())) queryCols.add(cm);
            if (bool(c.getPrimaryKey()) && idColumn == null) idColumn = cm;
        }
        if (idColumn == null && !cols.isEmpty()) idColumn = cols.get(0);

        m.put("columns", cols);
        m.put("formColumns", formCols);
        m.put("listColumns", listCols);
        m.put("queryColumns", queryCols);
        m.put("javaImports", new ArrayList<>(javaImports));
        // Per-subset imports so generated DTOs don't carry imports for types they
        // don't use (CreateRequest/UpdateRequest see only form fields; QueryRequest
        // only query fields). Entity + Response use every column, so they keep javaImports.
        m.put("formImports", importsFor(formCols));
        m.put("queryImports", importsFor(queryCols));
        m.put("idColumn", idColumn);

        boolean hasTenant = columns.stream().anyMatch(c -> "tenant_id".equals(c.getColumnName()));
        m.put("hasTenantId", hasTenant);
        String cn = t.getClassName();
        m.put("idPrefix", (cn == null || cn.isEmpty()) ? "X" : cn.substring(0, 1).toUpperCase());
        m.put("permissionPrefix", t.getModuleName() + ":" + t.getFeatureName());
        m.put("errorPrefix", cn == null ? "ENTITY" : cn.toUpperCase());
        return m;
    }

    private static List<String> importsFor(List<Map<String, Object>> cols) {
        TreeSet<String> imports = new TreeSet<>();
        for (Map<String, Object> c : cols) {
            addImport(imports, (String) c.get("javaType"));
        }
        return new ArrayList<>(imports);
    }

    private static void addImport(TreeSet<String> imports, String javaType) {
        switch (javaType) {
            case "BigDecimal" -> imports.add("java.math.BigDecimal");
            case "LocalDate" -> imports.add("java.time.LocalDate");
            case "LocalDateTime" -> imports.add("java.time.LocalDateTime");
            case "LocalTime" -> imports.add("java.time.LocalTime");
            default -> { /* String / Integer / Long / Double / Boolean — java.lang */ }
        }
    }

    private static boolean bool(Boolean b) {
        return Boolean.TRUE.equals(b);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
