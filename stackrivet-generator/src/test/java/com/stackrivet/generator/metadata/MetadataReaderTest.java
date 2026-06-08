package com.stackrivet.generator.metadata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * MetadataReader exclusion + type-composition logic, plus a mocked-JDBC
 * listTables path. The full readTable column iteration is exercised by the
 * cross-DB integration test (Phase 10.3) against real MySQL/PostgreSQL.
 */
@DisplayName("MetadataReader · exclusion + type composition + listTables")
class MetadataReaderTest {

    @Test
    @DisplayName("isExcluded hides sr_*, flyway, and caller-excluded tables")
    void isExcluded() {
        assertThat(MetadataReader.isExcluded("sr_sys_user", Set.of())).isTrue();
        assertThat(MetadataReader.isExcluded("SR_ASSET", Set.of())).isTrue();          // case-insensitive
        assertThat(MetadataReader.isExcluded("flyway_schema_history", Set.of())).isTrue();
        assertThat(MetadataReader.isExcluded("biz_order", Set.of("biz_order"))).isTrue();
        assertThat(MetadataReader.isExcluded("biz_order", Set.of())).isFalse();
        assertThat(MetadataReader.isExcluded(null, Set.of())).isTrue();
    }

    @Test
    @DisplayName("composeDbType preserves the tinyint(1) boolean idiom")
    void composeDbType() {
        assertThat(MetadataReader.composeDbType("TINYINT", 1)).isEqualTo("tinyint(1)");
        assertThat(MetadataReader.composeDbType("TINYINT", 4)).isEqualTo("tinyint");
        assertThat(MetadataReader.composeDbType("VARCHAR", 255)).isEqualTo("varchar");
        assertThat(MetadataReader.composeDbType("int8", 19)).isEqualTo("int8");
    }

    @Test
    @DisplayName("listTables returns user tables, excluding framework tables")
    void listTables_excludesFrameworkTables() throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        DatabaseMetaData md = mock(DatabaseMetaData.class);
        ResultSet rs = mock(ResultSet.class);

        when(ds.getConnection()).thenReturn(conn);
        when(conn.getMetaData()).thenReturn(md);
        when(conn.getCatalog()).thenReturn("stackrivet");
        when(conn.getSchema()).thenReturn(null);
        when(md.getTables("stackrivet", null, "%", new String[]{"TABLE"})).thenReturn(rs);
        // 4 rows then end: sr_asset (excluded), flyway (excluded), biz_order, biz_customer
        when(rs.next()).thenReturn(true, true, true, true, false);
        when(rs.getString("TABLE_NAME")).thenReturn(
                "sr_asset", "flyway_schema_history", "biz_order", "biz_customer");
        // REMARKS is read only for non-excluded rows (sr_asset + flyway are skipped
        // before their comment is fetched), so only two REMARKS reads happen.
        when(rs.getString("REMARKS")).thenReturn("Orders", "Customers");

        List<TableMeta> tables = new MetadataReader(ds).listTables(Set.of());

        assertThat(tables).extracting(TableMeta::name)
                .containsExactly("biz_order", "biz_customer");
        assertThat(tables.get(0).comment()).isEqualTo("Orders");
    }
}
