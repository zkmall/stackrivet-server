package com.stackrivet.asset.policy;

import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("UploadPolicy · contract")
class UploadPolicyTest {

    UploadPolicy policy;
    AssetProperties properties;

    @BeforeEach
    void setUp() {
        properties = new AssetProperties();
        properties.setMaxFileSize(1024);
        properties.setAllowedMimeTypes(Set.of("image/png"));
        properties.setAllowedExtensions(Set.of("png"));
        policy = new UploadPolicy(properties);
    }

    @Test
    @DisplayName("happy path · returns the lowercase extension")
    void happy_path_returns_extension() {
        MultipartFile file = new MockMultipartFile(
                "file", "logo.PNG", "image/png", new byte[]{1, 2, 3});
        assertThat(policy.accept(file)).isEqualTo("png");
    }

    @Test
    @DisplayName("rejects null + empty file with ASSET_EMPTY_400")
    void rejects_empty() {
        assertThatThrownBy(() -> policy.accept(null))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_EMPTY_400");
        MultipartFile empty = new MockMultipartFile("file", "x.png", "image/png", new byte[0]);
        assertThatThrownBy(() -> policy.accept(empty))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_EMPTY_400");
    }

    @Test
    @DisplayName("rejects oversize with ASSET_TOO_LARGE_413 · BEFORE checking mime")
    void rejects_oversize() {
        MultipartFile big = new MockMultipartFile(
                "file", "x.png", "image/png", new byte[2048]);
        assertThatThrownBy(() -> policy.accept(big))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_TOO_LARGE_413");
    }

    @Test
    @DisplayName("rejects forbidden MIME with ASSET_MIME_FORBIDDEN_400")
    void rejects_mime() {
        MultipartFile evil = new MockMultipartFile(
                "file", "x.exe", "application/x-msdownload", new byte[]{1});
        assertThatThrownBy(() -> policy.accept(evil))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_MIME_FORBIDDEN_400");
    }

    @Test
    @DisplayName("rejects null MIME when whitelist is non-empty")
    void rejects_null_mime() {
        MultipartFile noMime = new MockMultipartFile(
                "file", "x.png", null, new byte[]{1});
        assertThatThrownBy(() -> policy.accept(noMime))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_MIME_FORBIDDEN_400");
    }

    @Test
    @DisplayName("rejects forbidden extension with ASSET_EXTENSION_FORBIDDEN_400")
    void rejects_extension() {
        // mime is OK but extension mismatches whitelist
        MultipartFile renamed = new MockMultipartFile(
                "file", "actually.jpg", "image/png", new byte[]{1});
        assertThatThrownBy(() -> policy.accept(renamed))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_EXTENSION_FORBIDDEN_400");
    }

    @Test
    @DisplayName("empty whitelist = accept anything (opt-out policy)")
    void empty_whitelist_opts_out() {
        properties.setAllowedMimeTypes(Set.of());
        properties.setAllowedExtensions(Set.of());
        MultipartFile odd = new MockMultipartFile(
                "file", "weird.unknown", "application/exotic", new byte[]{1});
        assertThat(policy.accept(odd)).isEqualTo("unknown");
    }

    @Test
    @DisplayName("extractExtension handles dot-less, trailing-dot, dotfile")
    void extension_edge_cases() {
        assertThat(UploadPolicy.extractExtension(null)).isNull();
        assertThat(UploadPolicy.extractExtension("noext")).isNull();
        assertThat(UploadPolicy.extractExtension("trailing.")).isNull();
        assertThat(UploadPolicy.extractExtension(".dotfile")).isEqualTo("dotfile");
        assertThat(UploadPolicy.extractExtension("UPPER.JPG")).isEqualTo("jpg");
    }
}
