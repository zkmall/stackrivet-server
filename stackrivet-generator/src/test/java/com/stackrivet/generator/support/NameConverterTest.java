package com.stackrivet.generator.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Covers snake_case -> Pascal/camel/kebab conversions + prefix stripping. */
@DisplayName("NameConverter · naming conversions")
class NameConverterTest {

    @Test
    @DisplayName("Class name: PascalCase, optional prefix strip")
    void className() {
        assertThat(NameConverter.toClassName("biz_order")).isEqualTo("BizOrder");
        assertThat(NameConverter.toClassName("biz_order", "biz_")).isEqualTo("Order");
        assertThat(NameConverter.toClassName("sr_sys_user", "sr_")).isEqualTo("SysUser");
        assertThat(NameConverter.toClassName("customer")).isEqualTo("Customer");
        // prefix not present -> unchanged
        assertThat(NameConverter.toClassName("order", "biz_")).isEqualTo("Order");
    }

    @Test
    @DisplayName("Field name: camelCase")
    void fieldName() {
        assertThat(NameConverter.toFieldName("order_no")).isEqualTo("orderNo");
        assertThat(NameConverter.toFieldName("id")).isEqualTo("id");
        assertThat(NameConverter.toFieldName("avatar_asset_id")).isEqualTo("avatarAssetId");
    }

    @Test
    @DisplayName("Resource name: kebab-case, optional prefix strip")
    void resourceName() {
        assertThat(NameConverter.toResourceName("biz_order")).isEqualTo("biz-order");
        assertThat(NameConverter.toResourceName("biz_order", "biz_")).isEqualTo("order");
        assertThat(NameConverter.toResourceName("customer_contact", "")).isEqualTo("customer-contact");
    }

    @Test
    @DisplayName("classToKebab: PascalCase class name -> kebab resource path")
    void classToKebab() {
        assertThat(NameConverter.classToKebab("Order")).isEqualTo("order");
        assertThat(NameConverter.classToKebab("SysUser")).isEqualTo("sys-user");
        assertThat(NameConverter.classToKebab("CustomerContact")).isEqualTo("customer-contact");
    }

    @Test
    @DisplayName("pluralize: REST collection path")
    void pluralize() {
        assertThat(NameConverter.pluralize("ticket")).isEqualTo("tickets");
        assertThat(NameConverter.pluralize("order")).isEqualTo("orders");
        assertThat(NameConverter.pluralize("category")).isEqualTo("categories"); // consonant+y → ies
        assertThat(NameConverter.pluralize("box")).isEqualTo("boxes");           // x → es
        assertThat(NameConverter.pluralize("class")).isEqualTo("classes");       // s → es
        assertThat(NameConverter.pluralize("sys-user")).isEqualTo("sys-users");  // only last segment
        assertThat(NameConverter.pluralize("key")).isEqualTo("keys");            // vowel+y → s
    }

    @Test
    @DisplayName("decapitalize")
    void decapitalize() {
        assertThat(NameConverter.decapitalize("BizOrder")).isEqualTo("bizOrder");
        assertThat(NameConverter.decapitalize("X")).isEqualTo("x");
        assertThat(NameConverter.decapitalize("")).isEqualTo("");
    }
}
