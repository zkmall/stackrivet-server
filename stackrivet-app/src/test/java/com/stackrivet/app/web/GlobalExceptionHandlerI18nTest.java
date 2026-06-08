package com.stackrivet.app.web;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.web.R;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.ResponseEntity;

import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies {@code GlobalExceptionHandler.handleBusiness} localizes the {@code message} field of an
 * {@link ErrorCode}-thrown {@link BusinessException} per the request locale while keeping the wire
 * {@code code} stable, and that a legacy {@code (String, String)} throw still returns its raw message.
 * Uses the real {@link MessageSource} (same wiring as {@code I18nConfig}) and the real bundles,
 * so it doubles as a runtime smoke of the {@code error.<NAME>} keys without booting Spring.
 */
class GlobalExceptionHandlerI18nTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(Optional.empty(), messageSource());

    private static MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:i18n/messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        source.setFallbackToSystemLocale(false);
        return source;
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private R<Void> business(Locale locale, ErrorCode code, Object... args) {
        LocaleContextHolder.setLocale(locale);
        ResponseEntity<R<Void>> resp = handler.handleBusiness(new BusinessException(code, args), null);
        return resp.getBody();
    }

    @Test
    void argBearingMessageLocalizesAndKeepsCodeStable() {
        R<Void> en = business(Locale.ENGLISH, ErrorCode.SYSTEM_USER_NOT_FOUND_404, "U000000042");
        R<Void> zh = business(Locale.SIMPLIFIED_CHINESE, ErrorCode.SYSTEM_USER_NOT_FOUND_404, "U000000042");

        assertEquals("User not found: U000000042", en.getMessage());
        assertEquals("用户不存在：U000000042", zh.getMessage());
        // The wire code never localizes.
        assertEquals("SYSTEM_USER_NOT_FOUND_404", en.getCode());
        assertEquals("SYSTEM_USER_NOT_FOUND_404", zh.getCode());
    }

    @Test
    void apostrophesInArgBearingTemplatesRenderLiterally() {
        // The template doubles its apostrophes (''{0}'') so MessageFormat emits a single quote.
        R<Void> en = business(Locale.ENGLISH, ErrorCode.ASSET_MIME_FORBIDDEN_400, "text/x-evil");
        R<Void> zh = business(Locale.SIMPLIFIED_CHINESE, ErrorCode.ASSET_MIME_FORBIDDEN_400, "text/x-evil");

        assertEquals("MIME type 'text/x-evil' is not in the allow-list", en.getMessage());
        assertEquals("MIME 类型 'text/x-evil' 不在允许列表中", zh.getMessage());
    }

    @Test
    void numericArgsDoNotPickUpLocaleGrouping() {
        // 1500 must stay "1500", not become "1,500" — preserves the old string-concatenation output.
        R<Void> en = business(Locale.ENGLISH, ErrorCode.SYSTEM_ROLE_HAS_USERS_409, 1500L);
        assertEquals("Role still has 1500 assigned user(s); reassign them first.", en.getMessage());
    }

    @Test
    void legacyStringThrowStillReturnsRawMessage() {
        LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
        ResponseEntity<R<Void>> resp =
                handler.handleBusiness(new BusinessException("LEGACY_CODE_409", "raw legacy text"), null);
        assertEquals("raw legacy text", resp.getBody().getMessage());
        assertEquals("LEGACY_CODE_409", resp.getBody().getCode());
    }
}
