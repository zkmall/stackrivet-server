package com.stackrivet.asset.storage.oss;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.stackrivet.asset.storage.StorageAdapter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real round-trip of the native Aliyun OSS adapter against a live OSS bucket. Enabled only when
 * {@code STACKRIVET_ALIYUN_OSS_ENDPOINT} is set, so CI/dev without OSS credentials skip it. Proves
 * the adapter works against actual Aliyun OSS (signing, head, presign, delete) — not a mock.
 *
 * <pre>
 *   set -a; source .env; set +a
 *   mvn -o -pl stackrivet-asset -Dtest=AliyunOssStorageAdapterIT test
 * </pre>
 */
@EnabledIfEnvironmentVariable(named = "STACKRIVET_ALIYUN_OSS_ENDPOINT", matches = ".+")
@DisplayName("AliyunOssStorageAdapter · live Aliyun OSS round-trip")
class AliyunOssStorageAdapterIT {

    private static OSS oss;
    private static StorageAdapter adapter;
    private static String bucket;

    @BeforeAll
    static void connect() {
        String endpoint = System.getenv("STACKRIVET_ALIYUN_OSS_ENDPOINT");
        String key = System.getenv("STACKRIVET_ALIYUN_OSS_ACCESS_KEY");
        String secret = System.getenv("STACKRIVET_ALIYUN_OSS_SECRET_KEY");
        bucket = System.getenv("STACKRIVET_ALIYUN_OSS_BUCKET");
        oss = new OSSClientBuilder().build(endpoint, key, secret);
        adapter = new AliyunOssStorageAdapter(oss);
    }

    @Test
    @DisplayName("put → exists → presign → delete → not-exists, with a real SHA-256")
    void full_round_trip() throws Exception {
        byte[] data = "hello aliyun oss from stackrivet".getBytes(StandardCharsets.UTF_8);
        String objectKey = "it/probe-" + UUID.randomUUID() + ".txt";

        var put = adapter.putObject(bucket, objectKey, new ByteArrayInputStream(data), data.length, "text/plain");
        assertThat(put.bucket()).isEqualTo(bucket);
        assertThat(put.sizeBytes()).isEqualTo(data.length);
        assertThat(put.sha256()).matches("[0-9a-f]{64}"); // real SHA-256 streamed during upload

        assertThat(adapter.objectExists(bucket, objectKey)).as("uploaded object must exist in OSS").isTrue();

        String url = adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5));
        assertThat(url).contains("Signature").contains("Expires"); // a real OSS presigned URL

        adapter.deleteObject(bucket, objectKey);
        assertThat(adapter.objectExists(bucket, objectKey)).as("deleted object must be gone from OSS").isFalse();
    }

    @Test
    @DisplayName("multipart: initiate → uploadPart×2 → complete → assembled bytes verified via presigned GET")
    void multipart_round_trip() throws Exception {
        String objectKey = "it/multipart-" + UUID.randomUUID() + ".bin";
        byte[] part1 = new byte[1024 * 1024]; // 1 MiB — above OSS's 100 KiB non-final-part minimum
        Arrays.fill(part1, (byte) 'A');
        byte[] part2 = new byte[1024];
        Arrays.fill(part2, (byte) 'B');

        String uploadId = adapter.initiateMultipartUpload(bucket, objectKey, "application/octet-stream");
        assertThat(uploadId).isNotBlank();

        String etag1 = adapter.uploadPart(bucket, objectKey, uploadId, 1, new ByteArrayInputStream(part1), part1.length);
        String etag2 = adapter.uploadPart(bucket, objectKey, uploadId, 2, new ByteArrayInputStream(part2), part2.length);
        assertThat(etag1).isNotBlank();
        assertThat(etag2).isNotBlank();

        adapter.completeMultipartUpload(bucket, objectKey, uploadId,
                List.of(new StorageAdapter.PartRef(1, etag1), new StorageAdapter.PartRef(2, etag2)));
        assertThat(adapter.objectExists(bucket, objectKey)).as("completed multipart object must exist").isTrue();

        byte[] got = httpGet(adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5)));
        assertThat(got).as("assembled object = part1 ++ part2").hasSize(part1.length + part2.length);
        assertThat(sha256(got)).isEqualTo(sha256(concat(part1, part2)));

        adapter.deleteObject(bucket, objectKey);
        assertThat(adapter.objectExists(bucket, objectKey)).isFalse();
    }

    @Test
    @DisplayName("multipart abort: after abort the upload id is gone server-side (completing it fails)")
    void multipart_abort_discards_the_upload() throws Exception {
        String objectKey = "it/multipart-abort-" + UUID.randomUUID() + ".bin";
        byte[] part = new byte[8 * 1024];
        Arrays.fill(part, (byte) 'C');

        String uploadId = adapter.initiateMultipartUpload(bucket, objectKey, "application/octet-stream");
        String etag = adapter.uploadPart(bucket, objectKey, uploadId, 1, new ByteArrayInputStream(part), part.length);

        adapter.abortMultipartUpload(bucket, objectKey, uploadId);

        assertThat(adapter.objectExists(bucket, objectKey)).as("aborted upload must not materialize an object").isFalse();
        assertThatThrownBy(() -> adapter.completeMultipartUpload(bucket, objectKey, uploadId,
                List.of(new StorageAdapter.PartRef(1, etag))))
                .as("completing an aborted upload must fail").isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("presigned upload URL: a real HTTP PUT to it stores the object")
    void presigned_upload_url_accepts_a_real_put() throws Exception {
        String objectKey = "it/presigned-put-" + UUID.randomUUID() + ".txt";
        byte[] body = "presigned upload from stackrivet IT".getBytes(StandardCharsets.UTF_8);
        String mime = "text/plain";

        String url = adapter.createPresignedUploadUrl(bucket, objectKey, Duration.ofMinutes(5), mime);
        assertThat(url).contains(bucket);

        assertThat(httpPut(url, body, mime)).as("presigned PUT status").isBetween(200, 299);
        assertThat(adapter.objectExists(bucket, objectKey)).as("object stored via presigned PUT must exist").isTrue();
        assertThat(httpGet(adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5)))).isEqualTo(body);

        adapter.deleteObject(bucket, objectKey);
        assertThat(adapter.objectExists(bucket, objectKey)).isFalse();
    }

    @Test
    @DisplayName("objectSize · returns the stored size after put, -1 after delete")
    void object_size_reflects_storage() throws Exception {
        byte[] data = new byte[4096];
        Arrays.fill(data, (byte) 'Z');
        String objectKey = "it/size-" + UUID.randomUUID() + ".bin";

        adapter.putObject(bucket, objectKey, new ByteArrayInputStream(data), data.length, "application/octet-stream");
        assertThat(adapter.objectSize(bucket, objectKey)).as("size of stored object").isEqualTo(data.length);

        adapter.deleteObject(bucket, objectKey);
        assertThat(adapter.objectSize(bucket, objectKey)).as("size of absent object").isEqualTo(-1L);
    }

    @Test
    @DisplayName("client-direct multipart via presigned part URLs: PUT each part → complete → byte-match")
    void presigned_part_multipart_round_trip() throws Exception {
        String objectKey = "it/presigned-multipart-" + UUID.randomUUID() + ".bin";
        byte[] part1 = new byte[1024 * 1024]; // 1 MiB — above OSS's non-final-part minimum
        Arrays.fill(part1, (byte) 'M');
        byte[] part2 = new byte[2048];
        Arrays.fill(part2, (byte) 'N');

        String uploadId = adapter.initiateMultipartUpload(bucket, objectKey, "application/octet-stream");
        String url1 = adapter.createPresignedUploadPartUrl(bucket, objectKey, uploadId, 1, Duration.ofMinutes(5));
        String url2 = adapter.createPresignedUploadPartUrl(bucket, objectKey, uploadId, 2, Duration.ofMinutes(5));
        String etag1 = httpPutPart(url1, part1);
        String etag2 = httpPutPart(url2, part2);
        assertThat(etag1).as("part1 etag").isNotBlank();
        assertThat(etag2).as("part2 etag").isNotBlank();

        adapter.completeMultipartUpload(bucket, objectKey, uploadId,
                List.of(new StorageAdapter.PartRef(1, etag1), new StorageAdapter.PartRef(2, etag2)));
        assertThat(adapter.objectSize(bucket, objectKey)).isEqualTo((long) part1.length + part2.length);

        byte[] got = httpGet(adapter.createPresignedDownloadUrl(bucket, objectKey, Duration.ofMinutes(5)));
        assertThat(sha256(got)).as("assembled bytes").isEqualTo(sha256(concat(part1, part2)));

        adapter.deleteObject(bucket, objectKey);
        assertThat(adapter.objectExists(bucket, objectKey)).isFalse();
    }

    private static String httpPutPart(String url, byte[] body) throws Exception {
        HttpResponse<Void> resp = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(url)).PUT(HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(resp.statusCode()).as("presigned part PUT status").isBetween(200, 299);
        return resp.headers().firstValue("ETag").orElse("").replace("\"", "");
    }

    private static byte[] httpGet(String url) throws Exception {
        HttpResponse<byte[]> resp = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(resp.statusCode()).as("presigned GET status").isBetween(200, 299);
        return resp.body();
    }

    private static int httpPut(String url, byte[] body, String contentType) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(url)).header("Content-Type", contentType)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static String sha256(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    @AfterAll
    static void close() {
        if (oss != null) {
            oss.shutdown();
        }
    }
}
