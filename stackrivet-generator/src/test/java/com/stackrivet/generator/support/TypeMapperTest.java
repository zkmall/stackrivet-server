package com.stackrivet.generator.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the type-mapping table and the
 * asset / non-form-column / money heuristics, for both MySQL and
 * PostgreSQL type spellings.
 */
@DisplayName("TypeMapper · DB type -> Java/TS/control mapping (§3.4)")
class TypeMapperTest {

    @Test
    @DisplayName("Java type mapping covers the §3.4 table incl. cross-DB spellings")
    void javaTypeMapping() {
        assertThat(TypeMapper.toJavaType("varchar(255)")).isEqualTo("String");
        assertThat(TypeMapper.toJavaType("text")).isEqualTo("String");
        assertThat(TypeMapper.toJavaType("int")).isEqualTo("Integer");
        assertThat(TypeMapper.toJavaType("int4")).isEqualTo("Integer");          // pg
        assertThat(TypeMapper.toJavaType("bigint")).isEqualTo("Long");
        assertThat(TypeMapper.toJavaType("int8")).isEqualTo("Long");             // pg
        assertThat(TypeMapper.toJavaType("decimal(18,2)")).isEqualTo("BigDecimal");
        assertThat(TypeMapper.toJavaType("numeric")).isEqualTo("BigDecimal");    // pg
        assertThat(TypeMapper.toJavaType("tinyint(1)")).isEqualTo("Boolean");    // mysql bool idiom
        assertThat(TypeMapper.toJavaType("boolean")).isEqualTo("Boolean");
        assertThat(TypeMapper.toJavaType("bool")).isEqualTo("Boolean");          // pg
        assertThat(TypeMapper.toJavaType("tinyint")).isEqualTo("Integer");       // non-(1) tinyint
        assertThat(TypeMapper.toJavaType("date")).isEqualTo("LocalDate");
        assertThat(TypeMapper.toJavaType("datetime")).isEqualTo("LocalDateTime");
        assertThat(TypeMapper.toJavaType("timestamp")).isEqualTo("LocalDateTime");
        assertThat(TypeMapper.toJavaType("json")).isEqualTo("String");
        assertThat(TypeMapper.toJavaType("unknown_vendor_type")).isEqualTo("String");
    }

    @Test
    @DisplayName("TS type mapping: bigint + decimal -> string (JS precision safety)")
    void tsTypeMapping() {
        assertThat(TypeMapper.toTsType("varchar(255)")).isEqualTo("string");
        assertThat(TypeMapper.toTsType("int")).isEqualTo("number");
        assertThat(TypeMapper.toTsType("bigint")).isEqualTo("string");
        assertThat(TypeMapper.toTsType("decimal(18,2)")).isEqualTo("string");
        assertThat(TypeMapper.toTsType("tinyint(1)")).isEqualTo("boolean");
        assertThat(TypeMapper.toTsType("datetime")).isEqualTo("string");
    }

    @Test
    @DisplayName("Control type: asset column wins; type drives the rest")
    void controlTypeMapping() {
        assertThat(TypeMapper.toControlType("varchar(32)", "avatar_asset_id")).isEqualTo("asset");
        assertThat(TypeMapper.toControlType("tinyint(1)", "active")).isEqualTo("switch");
        assertThat(TypeMapper.toControlType("decimal(18,2)", "total_amount")).isEqualTo("number");
        assertThat(TypeMapper.toControlType("date", "born_on")).isEqualTo("date");
        assertThat(TypeMapper.toControlType("datetime", "paid_at")).isEqualTo("datetime");
        assertThat(TypeMapper.toControlType("text", "remark")).isEqualTo("textarea");
        assertThat(TypeMapper.toControlType("varchar(255)", "title")).isEqualTo("input");
    }

    @Test
    @DisplayName("Asset and non-form column detection")
    void columnHeuristics() {
        assertThat(TypeMapper.isAssetColumn("avatar_asset_id")).isTrue();
        assertThat(TypeMapper.isAssetColumn("name")).isFalse();
        assertThat(TypeMapper.isNonFormColumn("created_at")).isTrue();
        assertThat(TypeMapper.isNonFormColumn("tenant_id")).isTrue();
        assertThat(TypeMapper.isNonFormColumn("DELETED")).isTrue();   // case-insensitive
        assertThat(TypeMapper.isNonFormColumn("title")).isFalse();
    }
}
