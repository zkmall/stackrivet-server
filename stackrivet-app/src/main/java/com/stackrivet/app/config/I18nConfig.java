package com.stackrivet.app.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.util.List;
import java.util.Locale;

/**
 * Server-side i18n for the API layer (capability {@code api-localization}).
 *
 * <p>Localizes the {@code message} field of the {@link com.stackrivet.common.web.R}
 * error envelope and all Bean-Validation failure text according to the request's
 * {@code Accept-Language} header. English is the default; Simplified Chinese is
 * supported. The {@code code} field never localizes.
 *
 * <p><b>Locale / bundle naming trap:</b> Spring's
 * {@code ReloadableResourceBundleMessageSource} loads {@code messages_<lang>_<COUNTRY>.properties}
 * by the resolved {@link Locale}. The supported locales here use the
 * {@link Locale#SIMPLIFIED_CHINESE} (language {@code zh} + country {@code CN})
 * and {@link Locale#ENGLISH} constants so {@code messages_zh_CN.properties} is
 * actually hit. A {@code Locale.forLanguageTag("zh-CN")} or bare {@code Locale.CHINESE}
 * would risk missing the country-qualified bundle.
 */
@Configuration
public class I18nConfig {

    /**
     * Bean name MUST be {@code messageSource} so {@code ApplicationContext.getMessage(...)}
     * and Spring's validation infrastructure pick it up. Replaces Spring Boot's
     * default {@code MessageSourceAutoConfiguration} bean.
     */
    @Bean
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:i18n/messages");
        source.setDefaultEncoding("UTF-8");
        // A missing key degrades to the code itself rather than throwing
        // NoSuchMessageException — a bad i18n key must never become a 500.
        source.setUseCodeAsDefaultMessage(true);
        source.setFallbackToSystemLocale(false);   // unknown locale → default bundle, not the host's
        source.setCacheSeconds(3600);
        return source;
    }

    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setDefaultLocale(Locale.ENGLISH);
        resolver.setSupportedLocales(List.of(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE));
        return resolver;
    }

    /**
     * Routes JSR-380 constraint messages through the application {@link MessageSource}
     * instead of the validator's own {@code ValidationMessages.properties} bundle,
     * so {@code @NotBlank} / {@code @Size} / {@code @Email} etc. localize per request
     * locale via {@code messages[_zh_CN].properties}. Defining this bean makes
     * Spring Boot's {@code ValidationAutoConfiguration} back off.
     */
    @Bean
    public LocalValidatorFactoryBean getValidator(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }
}
