package com.stackrivet.asset.storage.s3;

import com.stackrivet.asset.storage.StorageAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Translation contract for the S3-compatible adapter (AWS SDK v2). No live S3 — the SDK
 * client is mocked, so this proves the adapter maps each operation to the right request and
 * that the SHA-256 is computed by streaming the upload through the digesting wrapper.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("S3CompatibleStorageAdapter · StorageAdapter → AWS SDK translation")
class S3CompatibleStorageAdapterTest {

    @Mock S3Client s3;
    @Mock S3Presigner presigner;

    private StorageAdapter adapter() {
        return new S3CompatibleStorageAdapter(s3, presigner, "s3");
    }

    @Test
    @DisplayName("kind() echoes the configured storage-type")
    void kind_echoes_configured() {
        assertThat(adapter().kind()).isEqualTo("s3");
    }

    @Test
    @DisplayName("putObject streams to the right bucket/key and computes the real SHA-256")
    void putObject_translates_and_hashes() throws Exception {
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        // Drain the request body so the DigestInputStream actually sees the bytes.
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(inv -> {
            RequestBody body = inv.getArgument(1);
            body.contentStreamProvider().newStream().readAllBytes();
            return PutObjectResponse.builder().build();
        });

        var result = adapter().putObject("bkt", "obj/key", new ByteArrayInputStream(data), data.length, "text/plain");

        assertThat(result.bucket()).isEqualTo("bkt");
        assertThat(result.objectKey()).isEqualTo("obj/key");
        assertThat(result.sizeBytes()).isEqualTo(5);
        // SHA-256("hello")
        assertThat(result.sha256())
                .isEqualTo("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824");

        ArgumentCaptor<PutObjectRequest> req = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(req.capture(), any(RequestBody.class));
        assertThat(req.getValue().bucket()).isEqualTo("bkt");
        assertThat(req.getValue().key()).isEqualTo("obj/key");
        assertThat(req.getValue().contentLength()).isEqualTo(5L);
    }

    @Test
    @DisplayName("objectExists → true when headObject succeeds")
    void exists_true_on_head_ok() {
        when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().build());
        assertThat(adapter().objectExists("bkt", "k")).isTrue();
    }

    @Test
    @DisplayName("objectExists → false on NoSuchKey (not an error)")
    void exists_false_on_no_such_key() {
        when(s3.headObject(any(HeadObjectRequest.class))).thenThrow(NoSuchKeyException.builder().build());
        assertThat(adapter().objectExists("bkt", "k")).isFalse();
    }

    @Test
    @DisplayName("deleteObject issues a DeleteObjectRequest for the bucket/key")
    void delete_translates() throws Exception {
        adapter().deleteObject("bkt", "k");
        ArgumentCaptor<DeleteObjectRequest> req = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(req.capture());
        assertThat(req.getValue().bucket()).isEqualTo("bkt");
        assertThat(req.getValue().key()).isEqualTo("k");
    }
}
