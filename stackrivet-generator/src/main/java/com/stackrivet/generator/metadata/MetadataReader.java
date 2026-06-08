package com.stackrivet.generator.metadata;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads physical table / column / primary-key / comment metadata from the live
 * datasource using vendor-neutral JDBC {@link DatabaseMetaData}, so the same
 * path works on MySQL 8.4 and PostgreSQL 18.4.
 *
 * <p>Framework tables ({@code sr_*}, {@code flyway_schema_history}) are excluded
 * from the importable list by default; callers may exclude already-imported
 * tables too.
 */
@Component
public class MetadataReader {

    /** Tables never offered for generation. */
    static final String SYSTEM_TABLE_PREFIX = "sr_";
    static final Set<String> EXCLUDED_EXACT = Set.of("flyway_schema_history");

    private final DataSource dataSource;

    public MetadataReader(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * @param alsoExclude additional table names to hide (e.g. already imported); may be null/empty
     * @return importable physical tables (name + comment; columns loaded by {@link #readTable})
     */
    public List<TableMeta> listTables(Set<String> alsoExclude) throws SQLException {
        Set<String> exclude = lowercase(alsoExclude);
        List<TableMeta> tables = new ArrayList<>();
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet rs = md.getTables(conn.getCatalog(), conn.getSchema(), "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    String name = rs.getString("TABLE_NAME");
                    if (isExcluded(name, exclude)) continue;
                    tables.add(new TableMeta(name, rs.getString("REMARKS"), List.of()));
                }
            }
        }
        return tables;
    }

    /** Read one physical table's comment, columns and primary key. */
    public TableMeta readTable(String tableName) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData md = conn.getMetaData();
            String catalog = conn.getCatalog();
            String schema = conn.getSchema();

            String comment = null;
            try (ResultSet rs = md.getTables(catalog, schema, tableName, new String[]{"TABLE"})) {
                if (rs.next()) comment = rs.getString("REMARKS");
            }

            Set<String> pks = new LinkedHashSet<>();
            try (ResultSet rs = md.getPrimaryKeys(catalog, schema, tableName)) {
                while (rs.next()) pks.add(rs.getString("COLUMN_NAME"));
            }

            List<ColumnMeta> columns = new ArrayList<>();
            try (ResultSet rs = md.getColumns(catalog, schema, tableName, "%")) {
                while (rs.next()) {
                    String col = rs.getString("COLUMN_NAME");
                    int size = rs.getInt("COLUMN_SIZE");
                    String dbType = composeDbType(rs.getString("TYPE_NAME"), size);
                    boolean nullable = rs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls;
                    columns.add(new ColumnMeta(col, dbType, size, nullable, pks.contains(col), rs.getString("REMARKS")));
                }
            }
            return new TableMeta(tableName, comment, columns);
        }
    }

    // --- pure helpers (unit-tested directly) ---

    /** A table is excluded if it is a framework table or in the caller's exclude set. */
    static boolean isExcluded(String tableName, Set<String> alsoExcludeLower) {
        if (tableName == null) return true;
        String lower = tableName.toLowerCase(Locale.ROOT);
        if (lower.startsWith(SYSTEM_TABLE_PREFIX)) return true;
        if (EXCLUDED_EXACT.contains(lower)) return true;
        return alsoExcludeLower != null && alsoExcludeLower.contains(lower);
    }

    /** Preserve the MySQL {@code tinyint(1)} boolean idiom; otherwise the bare type token. */
    static String composeDbType(String typeName, int size) {
        if (typeName == null) return "";
        String t = typeName.trim().toLowerCase(Locale.ROOT);
        if (t.equals("tinyint") && size == 1) return "tinyint(1)";
        return t;
    }

    private static Set<String> lowercase(Set<String> in) {
        if (in == null || in.isEmpty()) return Set.of();
        Set<String> out = new LinkedHashSet<>(in.size());
        for (String s : in) if (s != null) out.add(s.toLowerCase(Locale.ROOT));
        return out;
    }
}
