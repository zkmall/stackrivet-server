package com.stackrivet.asset.controller;

import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.asset.service.AssetService;
import com.stackrivet.asset.storage.local.LocalStorageAdapter;
import com.stackrivet.asset.vo.AssetCapabilitiesResponse;
import com.stackrivet.asset.vo.AssetSignedUrlResponse;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.web.R;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the HMAC-signed local download loopback (fix-asset-access-control):
 * AssetController#localStream authenticates by the URL signature (not a bearer header),
 * fails closed on a missing/forged/extended signature, and streams on a valid one.
 */
class AssetControllerTest {

    @TempDir
    Path tempRoot;

    private AssetService assetService;
    private LocalStorageAdapter adapter;
    private AssetController controller;
    private final String bucket = "default";
    private final String objectKey = "x/y/z.txt";

    @BeforeEach
    void setUp() throws Exception {
        AssetProperties props = new AssetProperties();
        props.getLocal().setRoot(tempRoot.toString());
        props.getLocal().setUrlSecret("unit-test-asset-url-secret-0123456789abcdef");
        adapter = new LocalStorageAdapter(props);
        byte[] body = "hello asset".getBytes(StandardCharsets.UTF_8);
        adapter.putObject(bucket, objectKey, new ByteArrayInputStream(body), body.length, "text/plain");
        assetService = mock(AssetService.class);
        controller = new AssetController(assetService, adapter, props);
    }

    private HttpServletRequest requestForKey() {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn("/api/v1/assets/local-stream/" + bucket + "/" + objectKey);
        return req;
    }

    private String parse(String url, String token) {
        String tail = url.substring(url.indexOf(token) + token.length());
        int amp = tail.indexOf('&');
        return amp >= 0 ? tail.substring(0, amp) : tail;
    }

    @Test
    @DisplayName("valid signature streams the file without a bearer header")
    void valid_signature_streams() {
        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        long expiresAt = Long.parseLong(parse(url, "expiresAt="));
        String sig = parse(url, "&sig=");

        Resource res = controller.localStream(bucket, expiresAt, sig, requestForKey());

        assertThat(res.exists()).isTrue();
    }

    @Test
    @DisplayName("download response echoes TTL even when signed URL also contains sig")
    void signed_download_response_parses_ttl_before_sig() {
        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        when(assetService.signedDownloadUrl("A000000001")).thenReturn(url);

        R<AssetSignedUrlResponse> response = controller.download("A000000001");

        assertThat(response.getData().downloadUrl()).isEqualTo(url);
        assertThat(response.getData().expiresInSeconds()).isBetween(240L, 300L);
    }

    @Test
    @DisplayName("download TTL parses an Aliyun OSS Expires= (absolute epoch) URL")
    void download_ttl_parses_oss_expires() {
        long expiresAt = System.currentTimeMillis() / 1000L + 300L;
        String ossUrl = "https://stackrivet.oss-us-west-1.aliyuncs.com/default/2026/06/A1.txt"
                + "?Expires=" + expiresAt + "&OSSAccessKeyId=LTAItest&Signature=abc%3D";
        when(assetService.signedDownloadUrl("A000000002")).thenReturn(ossUrl);

        R<AssetSignedUrlResponse> response = controller.download("A000000002");

        // Absolute-instant param: remaining seconds, not -1 (regression guard for the OSS bug).
        assertThat(response.getData().expiresInSeconds()).isBetween(240L, 300L);
    }

    @Test
    @DisplayName("download TTL parses an S3 X-Amz-Expires= (relative duration) URL")
    void download_ttl_parses_s3_xamz_expires() {
        String s3Url = "https://bucket.s3.us-east-1.amazonaws.com/default/2026/06/A1.txt"
                + "?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Date=20260602T000000Z"
                + "&X-Amz-Expires=300&X-Amz-SignedHeaders=host&X-Amz-Signature=def";
        when(assetService.signedDownloadUrl("A000000003")).thenReturn(s3Url);

        R<AssetSignedUrlResponse> response = controller.download("A000000003");

        // S3 encodes a validity DURATION, returned as-is.
        assertThat(response.getData().expiresInSeconds()).isEqualTo(300L);
    }

    @Test
    @DisplayName("capabilities report the Local backend with presigned + multipart disabled")
    void capabilities_local_disables_direct_upload() {
        R<AssetCapabilitiesResponse> response = controller.capabilities();

        AssetCapabilitiesResponse caps = response.getData();
        assertThat(caps.storageBackend()).isEqualTo("local");
        assertThat(caps.supportsPresignedUpload()).isFalse();
        assertThat(caps.supportsMultipartUpload()).isFalse();
        assertThat(caps.maxFileSize()).isPositive();
    }

    @Test
    @DisplayName("forged signature fails closed with 404 (no existence disclosure)")
    void forged_signature_404() {
        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        long expiresAt = Long.parseLong(parse(url, "expiresAt="));

        assertThatThrownBy(() -> controller.localStream(bucket, expiresAt, "forged-sig", requestForKey()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_NOT_FOUND_404");
    }

    @Test
    @DisplayName("missing signature fails closed with 404")
    void missing_signature_404() {
        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        long expiresAt = Long.parseLong(parse(url, "expiresAt="));

        assertThatThrownBy(() -> controller.localStream(bucket, expiresAt, null, requestForKey()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_NOT_FOUND_404");
    }

    @Test
    @DisplayName("extending expiresAt invalidates the signature → 404 (TTL cannot be forged)")
    void extended_expiry_404() {
        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        long expiresAt = Long.parseLong(parse(url, "expiresAt="));
        String sig = parse(url, "&sig=");

        assertThatThrownBy(() -> controller.localStream(bucket, expiresAt + 999_999, sig, requestForKey()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ASSET_NOT_FOUND_404");
    }
}
