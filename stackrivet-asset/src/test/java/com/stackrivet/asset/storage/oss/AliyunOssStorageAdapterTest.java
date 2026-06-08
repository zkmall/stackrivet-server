package com.stackrivet.asset.storage.oss;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectResult;
import com.stackrivet.asset.storage.StorageAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Translation contract for the native Aliyun OSS adapter. The OSS client is mocked, so this
 * proves the adapter delegates each operation to the right SDK call and computes the SHA-256
 * by streaming the upload through the digesting wrapper. No live OSS needed.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AliyunOssStorageAdapter · StorageAdapter → aliyun-sdk-oss translation")
class AliyunOssStorageAdapterTest {

    @Mock OSS oss;

    private StorageAdapter adapter() {
        return new AliyunOssStorageAdapter(oss);
    }

    @Test
    @DisplayName("kind() is aliyun_oss")
    void kind_is_aliyun_oss() {
        assertThat(adapter().kind()).isEqualTo("aliyun_oss");
    }

    @Test
    @DisplayName("putObject delegates to OSS and computes the real SHA-256")
    void putObject_translates_and_hashes() throws Exception {
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        when(oss.putObject(anyString(), anyString(), any(InputStream.class), any(ObjectMetadata.class)))
                .thenAnswer(inv -> {
                    InputStream in = inv.getArgument(2);
                    in.readAllBytes(); // drain → DigestInputStream updates
                    return new PutObjectResult();
                });

        var result = adapter().putObject("bkt", "obj/key", new ByteArrayInputStream(data), data.length, "text/plain");

        assertThat(result.bucket()).isEqualTo("bkt");
        assertThat(result.objectKey()).isEqualTo("obj/key");
        assertThat(result.sizeBytes()).isEqualTo(5);
        assertThat(result.sha256())
                .isEqualTo("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824");
        verify(oss).putObject(eq("bkt"), eq("obj/key"), any(InputStream.class), any(ObjectMetadata.class));
    }

    @Test
    @DisplayName("objectExists delegates to doesObjectExist")
    void exists_delegates() {
        when(oss.doesObjectExist("bkt", "k")).thenReturn(true);
        assertThat(adapter().objectExists("bkt", "k")).isTrue();
    }

    @Test
    @DisplayName("deleteObject delegates to OSS deleteObject")
    void delete_delegates() throws Exception {
        adapter().deleteObject("bkt", "k");
        verify(oss).deleteObject("bkt", "k");
    }
}
