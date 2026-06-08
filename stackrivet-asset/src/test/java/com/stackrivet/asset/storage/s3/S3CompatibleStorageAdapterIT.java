package com.stackrivet.asset.storage.s3;

import com.stackrivet.asset.storage.StorageAdapter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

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
 * Real S3 round-trip against a running MinIO server (S3-compatible) — proves the adapter works
 * against an actual object store, not just a mocked SDK. Enabled only when {@code MINIO_ENDPOINT}
 * is set, so CI/dev without MinIO skip it.
 *
 * <pre>
 *   # docker-compose brings up MinIO AND auto-creates the bucket with these creds:
 *   docker compose up -d minio createbuckets
 *   MINIO_ENDPOINT=http://localhost:9000 \
 *     mvn -o -pl stackrivet-asset -Dtest=S3CompatibleStorageAdapterIT test
 *   # MINIO_KEY / MINIO_SECRET default to stackrivet / stackrivet (matching docker-compose.yml).
 * </pre>
 */
@EnabledIfEnvironmentVariable(named = "MINIO_ENDPOINT", matches = ".+")
@DisplayName("S3CompatibleStorageAdapter · live MinIO round-trip")
class S3CompatibleStorageAdapterIT {

    private static final String BUCKET = "stackrivet-assets";
    private static StorageAdapter adapter;

    @BeforeAll
    static void connect() {
        String endpoint = System.getenv("MINIO_ENDPOINT");
        String key = System.getenv().getOrDefault("MINIO_KEY", "stackrivet");
        String secret = System.getenv().getOrDefault("MINIO_SECRET", "stackrivet");
        var creds = StaticCredentialsProvider.create(AwsBasicCredentials.create(key, secret));
        var pathStyle = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        S3Client s3 = S3Client.builder().region(Region.US_EAST_1)
                .endpointOverride(URI.create(endpoint)).credentialsProvider(creds)
                .serviceConfiguration(pathStyle).build();
        S3Presigner presigner = S3Presigner.builder().region(Region.US_EAST_1)
                .endpointOverride(URI.create(endpoint)).credentialsProvider(creds)
                .serviceConfiguration(pathStyle).build();
        adapter = new S3CompatibleStorageAdapter(s3, presigner, "s3");
    }

    @Test
    @DisplayName("put → exists → presign → delete → not-exists, with a real SHA-256")
    void full_round_trip() throws Exception {
        byte[] data = "hello minio from stackrivet".getBytes(StandardCharsets.UTF_8);
        String key = "it/probe-" + UUID.randomUUID() + ".txt";

        var put = adapter.putObject(BUCKET, key, new ByteArrayInputStream(data), data.length, "text/plain");
        assertThat(put.bucket()).isEqualTo(BUCKET);
        assertThat(put.sizeBytes()).isEqualTo(data.length);
        assertThat(put.sha256()).matches("[0-9a-f]{64}"); // a real SHA-256 streamed during upload

        assertThat(adapter.objectExists(BUCKET, key)).as("uploaded object must exist").isTrue();

        String url = adapter.createPresignedDownloadUrl(BUCKET, key, Duration.ofMinutes(5));
        assertThat(url).contains(BUCKET).contains("X-Amz-Signature"); // a real presigned S3 URL

        adapter.deleteObject(BUCKET, key);
        assertThat(adapter.objectExists(BUCKET, key)).as("deleted object must be gone").isFalse();
    }

    @Test
    @DisplayName("multipart: initiate → uploadPart×2 → complete → assembled bytes verified via presigned GET")
    void multipart_round_trip() throws Exception {
        String key = "it/multipart-" + UUID.randomUUID() + ".bin";
        byte[] part1 = new byte[5 * 1024 * 1024]; // 5 MiB — S3 requires every non-final part ≥ 5 MiB
        Arrays.fill(part1, (byte) 'A');
        byte[] part2 = new byte[1024];
        Arrays.fill(part2, (byte) 'B');

        String uploadId = adapter.initiateMultipartUpload(BUCKET, key, "application/octet-stream");
        assertThat(uploadId).isNotBlank();

        String etag1 = adapter.uploadPart(BUCKET, key, uploadId, 1, new ByteArrayInputStream(part1), part1.length);
        String etag2 = adapter.uploadPart(BUCKET, key, uploadId, 2, new ByteArrayInputStream(part2), part2.length);
        assertThat(etag1).isNotBlank();
        assertThat(etag2).isNotBlank();

        adapter.completeMultipartUpload(BUCKET, key, uploadId,
                List.of(new StorageAdapter.PartRef(1, etag1), new StorageAdapter.PartRef(2, etag2)));
        assertThat(adapter.objectExists(BUCKET, key)).as("completed multipart object must exist").isTrue();

        byte[] got = httpGet(adapter.createPresignedDownloadUrl(BUCKET, key, Duration.ofMinutes(5)));
        assertThat(got).as("assembled object = part1 ++ part2").hasSize(part1.length + part2.length);
        assertThat(sha256(got)).isEqualTo(sha256(concat(part1, part2)));

        adapter.deleteObject(BUCKET, key);
        assertThat(adapter.objectExists(BUCKET, key)).isFalse();
    }

    @Test
    @DisplayName("multipart abort: after abort the upload id is gone server-side (completing it fails)")
    void multipart_abort_discards_the_upload() throws Exception {
        String key = "it/multipart-abort-" + UUID.randomUUID() + ".bin";
        byte[] part = new byte[8 * 1024];
        Arrays.fill(part, (byte) 'C');

        String uploadId = adapter.initiateMultipartUpload(BUCKET, key, "application/octet-stream");
        String etag = adapter.uploadPart(BUCKET, key, uploadId, 1, new ByteArrayInputStream(part), part.length);

        adapter.abortMultipartUpload(BUCKET, key, uploadId);

        assertThat(adapter.objectExists(BUCKET, key)).as("aborted upload must not materialize an object").isFalse();
        assertThatThrownBy(() -> adapter.completeMultipartUpload(BUCKET, key, uploadId,
                List.of(new StorageAdapter.PartRef(1, etag))))
                .as("completing an aborted upload must fail").isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("presigned upload URL: a real HTTP PUT to it stores the object")
    void presigned_upload_url_accepts_a_real_put() throws Exception {
        String key = "it/presigned-put-" + UUID.randomUUID() + ".txt";
        byte[] body = "presigned upload from stackrivet IT".getBytes(StandardCharsets.UTF_8);
        String mime = "text/plain";

        String url = adapter.createPresignedUploadUrl(BUCKET, key, Duration.ofMinutes(5), mime);
        assertThat(url).contains(BUCKET);

        assertThat(httpPut(url, body, mime)).as("presigned PUT status").isBetween(200, 299);
        assertThat(adapter.objectExists(BUCKET, key)).as("object stored via presigned PUT must exist").isTrue();
        assertThat(httpGet(adapter.createPresignedDownloadUrl(BUCKET, key, Duration.ofMinutes(5)))).isEqualTo(body);

        adapter.deleteObject(BUCKET, key);
        assertThat(adapter.objectExists(BUCKET, key)).isFalse();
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
        // adapter holds an S3Client/S3Presigner; the JVM exits after the test so explicit close
        // is optional, but good hygiene would close them in a production wiring.
    }
}
