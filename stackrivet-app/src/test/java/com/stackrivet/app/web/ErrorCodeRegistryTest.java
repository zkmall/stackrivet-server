package com.stackrivet.app.web;

import com.stackrivet.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Build-time guard for the {@link ErrorCode} registry (capability {@code api-localization}):
 * every constant resolves a message in <em>both</em> bundles, the two bundles carry an identical
 * key set, no {@code error.*} bundle key is orphaned (no backing constant), and every wire
 * {@code code} convention. A typo'd code, a missing
 * translation, or a stray key fails the build here rather than shipping a raw key to a client.
 */
class ErrorCodeRegistryTest {

    private static final Properties EN = load("/i18n/messages.properties");
    private static final Properties ZH = load("/i18n/messages_zh_CN.properties");

    private static Properties load(String classpath) {
        Properties p = new Properties();
        try (InputStream is = ErrorCodeRegistryTest.class.getResourceAsStream(classpath)) {
            if (is == null) {
                throw new IllegalStateException("bundle not on classpath: " + classpath);
            }
            // Bundles are UTF-8 (I18nConfig#messageSource sets defaultEncoding=UTF-8);
            // Properties#load(InputStream) would mis-decode the Chinese as ISO-8859-1.
            p.load(new InputStreamReader(is, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return p;
    }

    @Test
    void everyErrorCodeHasAMessageKeyInBothBundles() {
        List<String> missingEn = new ArrayList<>();
        List<String> missingZh = new ArrayList<>();
        for (ErrorCode ec : ErrorCode.values()) {
            String key = ec.messageKey();
            if (!EN.containsKey(key)) {
                missingEn.add(key);
            }
            if (!ZH.containsKey(key)) {
                missingZh.add(key);
            }
        }
        assertTrue(missingEn.isEmpty(), "messages.properties is missing keys: " + missingEn);
        assertTrue(missingZh.isEmpty(), "messages_zh_CN.properties is missing keys: " + missingZh);
    }

    @Test
    void bothBundlesHaveAnIdenticalKeySet() {
        Set<String> en = new TreeSet<>(EN.stringPropertyNames());
        Set<String> zh = new TreeSet<>(ZH.stringPropertyNames());
        assertEquals(en, zh, "EN and zh_CN bundles must carry an identical key set");
    }

    @Test
    void noErrorKeyIsOrphanedWithoutAConstant() {
        Set<String> registryKeys = Arrays.stream(ErrorCode.values())
                .map(ErrorCode::messageKey)
                .collect(Collectors.toCollection(TreeSet::new));
        List<String> orphans = new ArrayList<>();
        for (String key : new TreeSet<>(EN.stringPropertyNames())) {
            if (key.startsWith("error.") && !registryKeys.contains(key)) {
                orphans.add(key);
            }
        }
        assertTrue(orphans.isEmpty(), "error.* keys with no backing ErrorCode constant: " + orphans);
    }

    @Test
    void everyWireCodeFollowsTheApiDesignConvention() {
        // §2.4: SCREAMING_SNAKE_CASE with a documented module/framework prefix and a _<HTTP>
        // suffix; AUTH_LOCKED is the one documented legacy exception (no suffix; the AUTH prefix
        // maps it to 401 in GlobalExceptionHandler#inferStatus).
        Pattern screamingSnake = Pattern.compile("[A-Z0-9]+(_[A-Z0-9]+)*");
        Set<String> httpSuffixes = Set.of("400", "401", "403", "404", "405", "409", "413", "415", "429", "500");
        List<String> violations = new ArrayList<>();
        for (ErrorCode ec : ErrorCode.values()) {
            String code = ec.code();
            boolean ok = screamingSnake.matcher(code).matches();
            if (ok && !code.equals("AUTH_LOCKED")) {
                int last = code.lastIndexOf('_');
                String suffix = last >= 0 ? code.substring(last + 1) : "";
                ok = httpSuffixes.contains(suffix);
            }
            if (!ok) {
                violations.add(ec.name() + " -> " + code);
            }
        }
        assertTrue(violations.isEmpty(), "wire codes with a non-conforming prefix: " + violations);
    }
}
