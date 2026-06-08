package com.stackrivet.app.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@code api-localization} capability: error-code + JSR-380 keys
 * resolve per locale, bundle naming aligns with {@link Locale#SIMPLIFIED_CHINESE},
 * and a missing key degrades to the code (never throws).
 *
 * <p>Builds the MessageSource via the real {@link I18nConfig} bean factory method
 * so the test exercises exactly the production configuration (same basename,
 * encoding, useCodeAsDefaultMessage). No Spring context needed.
 */
@DisplayName("api-localization · MessageSource resolves en + zh_CN")
class I18nMessageSourceTest {

    private final MessageSource messageSource = new I18nConfig().messageSource();

    @Test
    @DisplayName("framework error code · English vs Chinese")
    void error_code_localizes() {
        String en = messageSource.getMessage("error.PERM_403", null, Locale.ENGLISH);
        String zh = messageSource.getMessage("error.PERM_403", null, Locale.SIMPLIFIED_CHINESE);
        assertThat(en).isEqualTo("You do not have permission to perform this action");
        assertThat(zh).isEqualTo("您没有执行此操作的权限");
        assertThat(zh).isNotEqualTo(en);
    }

    @Test
    @DisplayName("JSR-380 NotBlank key · English vs Chinese")
    void validation_key_localizes() {
        String en = messageSource.getMessage(
                "jakarta.validation.constraints.NotBlank.message", null, Locale.ENGLISH);
        String zh = messageSource.getMessage(
                "jakarta.validation.constraints.NotBlank.message", null, Locale.SIMPLIFIED_CHINESE);
        assertThat(en).isEqualTo("must not be blank");
        assertThat(zh).isEqualTo("不能为空");
    }

    @Test
    @DisplayName("country-qualified bundle · Locale.SIMPLIFIED_CHINESE (zh_CN) hits messages_zh_CN.properties")
    void zh_cn_locale_hits_country_qualified_bundle() {
        // SIMPLIFIED_CHINESE = language zh + country CN → messages_zh_CN.properties.
        // A bare Locale.CHINESE (zh, no country) or forLanguageTag mismatch would
        // miss the country-qualified bundle and fall back to English.
        String zh = messageSource.getMessage("error.AUTH_401", null, Locale.SIMPLIFIED_CHINESE);
        assertThat(zh).isEqualTo("需要先登录认证");
    }

    @Test
    @DisplayName("unknown locale falls back to default (English) bundle, not the host locale")
    void unknown_locale_falls_back_to_default() {
        // fallbackToSystemLocale=false → an unsupported locale resolves the default bundle.
        String fr = messageSource.getMessage("error.SYSTEM_500", null, Locale.FRENCH);
        assertThat(fr).isEqualTo("Internal server error");
    }

    @Test
    @DisplayName("missing key degrades to the code · never throws NoSuchMessageException")
    void missing_key_returns_code() {
        // useCodeAsDefaultMessage=true → a bad i18n key must never become a 500.
        String resolved = messageSource.getMessage("error.DOES_NOT_EXIST", null, Locale.ENGLISH);
        assertThat(resolved).isEqualTo("error.DOES_NOT_EXIST");
    }
}
