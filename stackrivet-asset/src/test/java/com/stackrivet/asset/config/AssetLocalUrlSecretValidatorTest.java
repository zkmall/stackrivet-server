package com.stackrivet.asset.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AssetLocalUrlSecretValidator")
class AssetLocalUrlSecretValidatorTest {

    @Test
    @DisplayName("production-class local storage rejects the dev URL secret")
    void prod_local_rejects_dev_default() {
        AssetProperties props = new AssetProperties();
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        AssetLocalUrlSecretValidator validator = new AssetLocalUrlSecretValidator(props, env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("stackrivet.asset.local.url-secret")
                .hasMessageContaining("storage-type=local");
    }

    @Test
    @DisplayName("production-class local storage accepts a strong custom URL secret")
    void prod_local_accepts_strong_secret() {
        AssetProperties props = new AssetProperties();
        props.getLocal().setUrlSecret("unit-test-local-url-secret-0123456789abcdef");
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("aliyun");

        AssetLocalUrlSecretValidator validator = new AssetLocalUrlSecretValidator(props, env);

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("production-class object storage does not validate the local URL secret")
    void prod_s3_skips_local_secret() {
        AssetProperties props = new AssetProperties();
        props.setStorageType("s3");
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        AssetLocalUrlSecretValidator validator = new AssetLocalUrlSecretValidator(props, env);

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }
}
