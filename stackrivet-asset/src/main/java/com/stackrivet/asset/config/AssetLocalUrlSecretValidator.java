package com.stackrivet.asset.config;

import com.stackrivet.security.jwt.JwtProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Production fail-fast guard for LocalStorageAdapter loopback download URLs.
 *
 * <p>The local adapter's {@code /local-stream} endpoint is authenticated by an
 * HMAC signature in the URL so browser downloads work without a bearer header.
 * That is safe only when production-class deployments override the dev secret.
 */
@Component
public class AssetLocalUrlSecretValidator {

    private static final Logger log = LoggerFactory.getLogger(AssetLocalUrlSecretValidator.class);

    private final AssetProperties properties;
    private final Environment environment;

    public AssetLocalUrlSecretValidator(AssetProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        boolean localStorage = "local".equalsIgnoreCase(properties.getStorageType());
        if (!localStorage) {
            return;
        }

        String secret = properties.getLocal().getUrlSecret();
        boolean productionProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(JwtProperties.PRODUCTION_PROFILES::contains);
        boolean devDefault = AssetProperties.DEV_DEFAULT_LOCAL_URL_SECRET.equals(secret);
        int bytes = secret == null ? 0 : secret.getBytes(StandardCharsets.UTF_8).length;

        if (productionProfile) {
            if (devDefault || bytes < AssetProperties.MIN_LOCAL_URL_SECRET_BYTES) {
                throw new IllegalStateException(
                        "stackrivet.asset.local.url-secret is unset, too short, or equals the dev " +
                        "default while storage-type=local and a production-class profile is active. " +
                        "Set STACKRIVET_ASSET_LOCAL_URL_SECRET to a random value of at least " +
                        AssetProperties.MIN_LOCAL_URL_SECRET_BYTES + " bytes, or switch " +
                        "stackrivet.asset.storage-type to s3 / aliyun_oss.");
            }
            log.info("Local asset URL HMAC secret accepted ({} bytes) for production-class profile.", bytes);
            return;
        }

        if (devDefault) {
            log.warn("Using the documented dev-only local asset URL HMAC secret. Override " +
                    "STACKRIVET_ASSET_LOCAL_URL_SECRET before any user-facing local-storage deployment.");
        }
    }
}
