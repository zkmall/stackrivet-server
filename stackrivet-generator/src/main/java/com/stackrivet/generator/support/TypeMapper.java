package com.stackrivet.generator.support;

import java.util.Set;

/**
 * Pure DB-type → Java / TypeScript / form-control mapping per
 * Vendor-neutral: accepts MySQL and
 * PostgreSQL type names (the metadata reader may append a size, e.g.
 * {@code tinyint(1)}, which is the MySQL boolean idiom).
 *
 * <p>No Spring, no DB — a set of total functions so the §3.4 table is covered
 * by a plain unit test.
 */
public final class TypeMapper {

    private TypeMapper() {}

    /** Audit / framework columns kept out of the default form (§3.4 rules). */
    public static final Set<String> NON_FORM_COLUMNS = Set.of(
            "id", "tenant_id", "created_at", "updated_at",
            "created_by", "updated_by", "deleted", "deleted_at");

    /** @return true when this column should be hidden from the generated form by default. */
    public static boolean isNonFormColumn(String columnName) {
        return columnName != null && NON_FORM_COLUMNS.contains(columnName.toLowerCase());
    }

    /** @return true for {@code *_asset_id} columns (default to an asset-uploader control). */
    public static boolean isAssetColumn(String columnName) {
        return columnName != null && columnName.toLowerCase().endsWith("_asset_id");
    }

    /** Normalise a vendor type to a lowercase base token, keeping the {@code tinyint(1)} idiom. */
    private static String normalise(String dbType) {
        if (dbType == null) return "";
        String t = dbType.trim().toLowerCase();
        if (t.startsWith("tinyint(1)")) return "tinyint(1)";
        int paren = t.indexOf('(');
        if (paren >= 0) t = t.substring(0, paren);
        return t.trim();
    }

    /** DB type → Java type. Money/decimal → BigDecimal (never double). */
    public static String toJavaType(String dbType) {
        String t = normalise(dbType);
        return switch (t) {
            case "tinyint(1)", "boolean", "bool", "bit" -> "Boolean";
            case "tinyint", "smallint", "int2", "mediumint", "int", "integer", "int4", "serial" -> "Integer";
            case "bigint", "int8", "bigserial" -> "Long";
            case "decimal", "numeric", "money" -> "BigDecimal";
            case "float", "real", "double", "double precision" -> "Double";
            case "date" -> "LocalDate";
            case "datetime", "timestamp", "timestamptz", "timestamp without time zone", "timestamp with time zone" -> "LocalDateTime";
            case "time" -> "LocalTime";
            default -> "String"; // varchar, char, text, json, jsonb, uuid, enum, etc.
        };
    }

    /** DB type → TypeScript type. bigint/decimal → string (JS precision safety). */
    public static String toTsType(String dbType) {
        String t = normalise(dbType);
        return switch (t) {
            case "tinyint(1)", "boolean", "bool", "bit" -> "boolean";
            case "tinyint", "smallint", "int2", "mediumint", "int", "integer", "int4", "serial",
                 "float", "real", "double", "double precision" -> "number";
            case "bigint", "int8", "bigserial", "decimal", "numeric", "money" -> "string";
            default -> "string"; // varchar/text/date/datetime/json → string
        };
    }

    /**
     * DB type + column name → default form control. Heuristics: {@code *_asset_id}
     * → asset uploader; an explicit dict code → select (resolved by the caller);
     * otherwise by type. Always overridable by the operator.
     */
    public static String toControlType(String dbType, String columnName) {
        if (isAssetColumn(columnName)) return "asset";
        String t = normalise(dbType);
        return switch (t) {
            case "tinyint(1)", "boolean", "bool", "bit" -> "switch";
            case "tinyint", "smallint", "int2", "mediumint", "int", "integer", "int4", "serial",
                 "bigint", "int8", "bigserial" -> "number";
            case "decimal", "numeric", "money", "float", "real", "double", "double precision" -> "number";
            case "date" -> "date";
            case "datetime", "timestamp", "timestamptz", "timestamp without time zone", "timestamp with time zone" -> "datetime";
            case "text", "mediumtext", "longtext", "tinytext", "json", "jsonb" -> "textarea";
            default -> "input"; // varchar, char, uuid, etc.
        };
    }
}
