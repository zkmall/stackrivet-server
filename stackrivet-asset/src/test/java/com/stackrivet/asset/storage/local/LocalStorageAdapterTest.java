package com.stackrivet.asset.storage.local;

import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.asset.storage.StorageAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("LocalStorageAdapter · contract")
class LocalStorageAdapterTest {

    @TempDir Path tempDir;
    LocalStorageAdapter adapter;

    @BeforeEach
    void setUp() {
        AssetProperties props = new AssetProperties();
        props.getLocal().setRoot(tempDir.toString());
        adapter = new LocalStorageAdapter(props);
    }

    @Test
    @DisplayName("kind() returns 'local' · this string is stored in sr_asset.storage_backend")
    void kind_is_local() {
        assertThat(adapter.kind()).isEqualTo("local");
    }

    @Test
    @DisplayName("putObject writes bytes + returns matching sha256 + size")
    void put_writes_bytes_and_returns_metadata() throws IOException, NoSuchAlgorithmException {
        byte[] payload = "stackrivet asset test payload".getBytes();
        String expectedSha = sha256Hex(payload);

        StorageAdapter.PutResult result = adapter.putObject(
                "default", "default/2026/05/" + expectedSha, new ByteArrayInputStream(payload),
                payload.length, "text/plain");

        assertThat(result.bucket()).isEqualTo("default");
        assertThat(result.sizeBytes()).isEqualTo(payload.length);
        assertThat(result.sha256()).isEqualTo(expectedSha);

        Path written = tempDir.resolve("default").resolve("default/2026/05").resolve(expectedSha);
        assertThat(Files.exists(written)).isTrue();
        assertThat(Files.readAllBytes(written)).isEqualTo(payload);
    }

    @Test
    @DisplayName("objectExists reports true after put, false after delete")
    void object_exists_roundtrip() throws IOException {
        adapter.putObject("default", "x/y/z", new ByteArrayInputStream(new byte[]{1, 2, 3}), 3, "application/octet-stream");
        assertThat(adapter.objectExists("default", "x/y/z")).isTrue();
        adapter.deleteObject("default", "x/y/z");
        assertThat(adapter.objectExists("default", "x/y/z")).isFalse();
    }

    @Test
    @DisplayName("deleteObject is idempotent · missing object does NOT throw")
    void delete_missing_does_not_throw() throws IOException {
        adapter.deleteObject("default", "never/written/key");  // no exception expected
        assertThat(adapter.objectExists("default", "never/written/key")).isFalse();
    }

    @Test
    @DisplayName("putObject rejects size mismatch and cleans up the partial file")
    void put_size_mismatch_cleanup() {
        byte[] payload = "12345".getBytes();
        // declared 10 bytes but only 5 will be written → must throw and clean up
        assertThatThrownBy(() -> adapter.putObject(
                "default", "bad/size/key", new ByteArrayInputStream(payload), 10L, "application/octet-stream"))
                .isInstanceOf(StorageAdapter.StorageException.class)
                .hasMessageContaining("size mismatch");
        assertThat(adapter.objectExists("default", "bad/size/key")).isFalse();
    }

    @Test
    @DisplayName("path-traversal attempts are rejected before any IO")
    void path_traversal_rejected() {
        assertThatThrownBy(() -> adapter.resolveSafe("default", "../escape"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Illegal objectKey");
        assertThatThrownBy(() -> adapter.resolveSafe("../escape", "x/y"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Illegal bucket");
        assertThatThrownBy(() -> adapter.resolveSafe("default", "/absolute/key"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Illegal objectKey");
        assertThatThrownBy(() -> adapter.resolveSafe("a/b", "ok"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("createPresignedDownloadUrl emits the local scheme + expiresAt + HMAC sig")
    void presigned_download_url_local_scheme() {
        String url = adapter.createPresignedDownloadUrl("default", "x/y/z", java.time.Duration.ofMinutes(5));
        assertThat(url).startsWith("stackrivet-local://default/x/y/z?expiresAt=");
        // The URL is now HMAC-signed: ...?expiresAt=<sec>&sig=<base64url>
        assertThat(url).contains("&sig=");
        // Pull the timestamp out (between expiresAt= and &sig=) and confirm it's within 6 minutes of now.
        String tail = url.substring(url.indexOf("expiresAt=") + "expiresAt=".length());
        long expires = Long.parseLong(tail.substring(0, tail.indexOf("&sig=")));
        long now = System.currentTimeMillis() / 1000L;
        assertThat(expires).isBetween(now + 240, now + 360);
        // The signature validates for the same (bucket, objectKey, expiresAt) and is tamper-evident.
        assertThat(adapter.verifyDownloadSignature("default", "x/y/z", expires,
                tail.substring(tail.indexOf("&sig=") + "&sig=".length()))).isTrue();
        assertThat(adapter.verifyDownloadSignature("default", "x/y/z", expires + 1,
                tail.substring(tail.indexOf("&sig=") + "&sig=".length()))).isFalse();
    }

    @Test
    @DisplayName("multipart + presigned-PUT methods throw UnsupportedOperation on the local adapter")
    void w6_methods_unsupported() {
        assertThatThrownBy(() -> adapter.createPresignedUploadUrl("default", "k", java.time.Duration.ofSeconds(60), "image/png"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> adapter.initiateMultipartUpload("default", "k", "image/png"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> adapter.uploadPart("default", "k", "upload-id", 1, new ByteArrayInputStream(new byte[0]), 0L))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> adapter.completeMultipartUpload("default", "k", "upload-id", java.util.List.of()))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> adapter.abortMultipartUpload("default", "k", "upload-id"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // --- helpers ---

    private static String sha256Hex(byte[] data) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
}
