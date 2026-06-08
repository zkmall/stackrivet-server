package com.stackrivet.generator.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generator name allow-lists ({@link GenNamePatterns}) are wired into the
 * import/update request DTOs via {@code @Pattern}; this verifies the regexes accept
 * legitimate names and reject separators, dots and other characters that are not
 * valid identifiers.
 */
@DisplayName("GenNamePatterns · generator name allow-lists")
class GenNamePatternsTest {

    @Test
    @DisplayName("MODULE_NAME · simple names ok; traversal / separators rejected; blank ok")
    void moduleName() {
        assertThat("orders".matches(GenNamePatterns.MODULE_NAME)).isTrue();
        assertThat("user-profile".matches(GenNamePatterns.MODULE_NAME)).isTrue();
        assertThat("".matches(GenNamePatterns.MODULE_NAME)).isTrue();          // blank → derive default
        assertThat("../../etc".matches(GenNamePatterns.MODULE_NAME)).isFalse();
        assertThat("a/b".matches(GenNamePatterns.MODULE_NAME)).isFalse();
        assertThat("a.b".matches(GenNamePatterns.MODULE_NAME)).isFalse();
        assertThat("-leading".matches(GenNamePatterns.MODULE_NAME)).isFalse();
    }

    @Test
    @DisplayName("JAVA_PACKAGE · dotted identifiers ok; slashes / double-dot / trailing-dot rejected")
    void javaPackage() {
        assertThat("com.acme.orders".matches(GenNamePatterns.JAVA_PACKAGE)).isTrue();
        assertThat("single".matches(GenNamePatterns.JAVA_PACKAGE)).isTrue();
        assertThat("".matches(GenNamePatterns.JAVA_PACKAGE)).isTrue();
        assertThat("com/acme".matches(GenNamePatterns.JAVA_PACKAGE)).isFalse();
        assertThat("com..acme".matches(GenNamePatterns.JAVA_PACKAGE)).isFalse();
        assertThat("com.acme.".matches(GenNamePatterns.JAVA_PACKAGE)).isFalse();
        assertThat("com.acme.../x".matches(GenNamePatterns.JAVA_PACKAGE)).isFalse();
    }

    @Test
    @DisplayName("CLASS_NAME · alphanumeric class names ok; punctuation / spaces rejected")
    void className() {
        assertThat("OrderItem".matches(GenNamePatterns.CLASS_NAME)).isTrue();
        assertThat("".matches(GenNamePatterns.CLASS_NAME)).isTrue();
        assertThat("Order;DROP".matches(GenNamePatterns.CLASS_NAME)).isFalse();
        assertThat("Order Name".matches(GenNamePatterns.CLASS_NAME)).isFalse();
        assertThat("1Order".matches(GenNamePatterns.CLASS_NAME)).isFalse();
    }

    @Test
    @DisplayName("SQL_IDENTIFIER · required table name; blank and bad starts rejected")
    void sqlIdentifier() {
        assertThat("biz_order".matches(GenNamePatterns.SQL_IDENTIFIER)).isTrue();
        assertThat("".matches(GenNamePatterns.SQL_IDENTIFIER)).isFalse();      // required
        assertThat("1bad".matches(GenNamePatterns.SQL_IDENTIFIER)).isFalse();
        assertThat("a;b".matches(GenNamePatterns.SQL_IDENTIFIER)).isFalse();
        assertThat("a b".matches(GenNamePatterns.SQL_IDENTIFIER)).isFalse();
    }

    @Test
    @DisplayName("SQL_IDENTIFIER_OR_BLANK · prefix or empty")
    void sqlIdentifierOrBlank() {
        assertThat("biz_".matches(GenNamePatterns.SQL_IDENTIFIER_OR_BLANK)).isTrue();
        assertThat("".matches(GenNamePatterns.SQL_IDENTIFIER_OR_BLANK)).isTrue();
        assertThat("../".matches(GenNamePatterns.SQL_IDENTIFIER_OR_BLANK)).isFalse();
    }
}
