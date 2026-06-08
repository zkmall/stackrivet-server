package com.stackrivet.asset.storage.local;

import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.asset.storage.StorageAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.List;
import java.util.HexFormat;

/**
 * Filesystem-backed {@link StorageAdapter}.
 *
 * <p>Writes under {@code <root>/<bucket>/<objectKey>}; the service-layer
 * caller is expected to construct {@code objectKey} so it scopes per tenant
 * (e.g. {@code <tenant_id>/<yyyy>/<MM>/<sha256>}). Adapter does not impose
 * a key scheme.
 *
 * <p>The Local adapter implements the core object operations
 * ({@link #putObject}, {@link #deleteObject}, {@link #objectExists})
 * plus {@link #createPresignedDownloadUrl}, which returns a loopback signed-URL
 * that simply round-trips the key — a Controller downstream of this adapter
 * trades that URL for an in-process stream because there is no separate
 * object-store endpoint to redirect to.
 *
 * <p>The presigned-upload and multipart methods are intentionally
 * {@link UnsupportedOperationException}: the full contract is shipped so the
 * S3-compatible / Aliyun adapters implement it without breaking the interface.
 */
public class LocalStorageAdapter implements StorageAdapter {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageAdapter.class);

    /** Token mark to distinguish a Local-adapter signed URL from a real S3/OSS one. */
    static final String SIGNED_URL_SCHEME = "stackrivet-local://";

    private final AssetProperties properties;
    private final Path root;

    public LocalStorageAdapter(AssetProperties properties) {
        this.properties = properties;
        this.root = Path.of(properties.getLocal().getRoot()).toAbsolutePath().normalize();
    }

    @Override
    public String kind() {
        return "local";
    }

    @Override
    public PutResult putObject(String bucket, String objectKey, InputStream content, long sizeBytes, String mimeType) throws IOException {
        Path target = resolveSafe(bucket, objectKey);
        Files.createDirectories(target.getParent());
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed available on every JDK 21+ platform per JEP-273.
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
        long written = 0L;
        try (OutputStream out = Files.newOutputStream(target)) {
            byte[] buf = new byte[8 * 1024];
            int n;
            while ((n = content.read(buf)) != -1) {
                out.write(buf, 0, n);
                sha.update(buf, 0, n);
                written += n;
            }
        }
        if (written != sizeBytes) {
            // Best-effort cleanup; do NOT swallow the IO error if delete fails.
            try { Files.deleteIfExists(target); } catch (IOException ignored) {}
            throw new StorageException(
                    "putObject size mismatch · declared=" + sizeBytes + " actual=" + written);
        }
        String hex = HexFormat.of().formatHex(sha.digest());
        log.debug("LocalStorageAdapter putObject ok · bucket={} key={} sha256={} size={}",
                bucket, objectKey, hex, written);
        return new PutResult(bucket, objectKey, written, hex);
    }

    @Override
    public String createPresignedUploadUrl(String bucket, String objectKey, Duration ttl, String mimeType) {
        throw new UnsupportedOperationException(
                "Presigned uploads not supported by the Local adapter. " +
                "Use POST /api/v1/assets/upload (multipart) instead, " +
                "or switch storage-type to s3 / aliyun_oss.");
    }

    @Override
    public String createPresignedDownloadUrl(String bucket, String objectKey, Duration ttl) {
        // Loopback URL: the AssetController turns this back into an in-process
        // FileSystemResource stream after validating the signature + TTL. Format is
        // <scheme>bucket/objectKey?expiresAt=<epochSeconds>&sig=<hmac>.
        // This method is reached only after AssetServiceImpl.signedDownloadUrl has run
        // accessPolicy.canRead, so a valid signature is proof of mint-time authorization.
        long expiresAt = System.currentTimeMillis() / 1000L + ttl.toSeconds();
        String sig = computeSignature(bucket, objectKey, expiresAt);
        return SIGNED_URL_SCHEME + bucket + "/" + objectKey + "?expiresAt=" + expiresAt + "&sig=" + sig;
    }

    /**
     * Verifies the HMAC signature on a loopback download URL. The signature binds
     * {@code bucket}, {@code objectKey} and {@code expiresAt}, so it cannot be forged
     * without the secret nor can {@code expiresAt} be extended. Constant-time compare.
     *
     * @return true iff {@code sig} matches the recomputed HMAC for these parameters.
     */
    public boolean verifyDownloadSignature(String bucket, String objectKey, long expiresAt, String sig) {
        if (sig == null || sig.isBlank()) {
            return false;
        }
        String expected = computeSignature(bucket, objectKey, expiresAt);
        return MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                sig.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Base64URL HMAC-SHA256 over the canonical {@code bucket\nobjectKey\nexpiresAt}. */
    private String computeSignature(String bucket, String objectKey, long expiresAt) {
        String canonical = bucket + "\n" + objectKey + "\n" + expiresAt;
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    properties.getLocal().getUrlSecret().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    "HmacSHA256"));
            byte[] raw = mac.doFinal(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (java.security.NoSuchAlgorithmException | java.security.InvalidKeyException e) {
            // HmacSHA256 is guaranteed on every JDK; a misconfigured secret is the only real cause.
            throw new IllegalStateException("Unable to sign local asset URL", e);
        }
    }

    @Override
    public String initiateMultipartUpload(String bucket, String objectKey, String mimeType) {
        throw new UnsupportedOperationException("Multipart uploads are not supported by the Local adapter; use the S3-compatible adapter.");
    }

    @Override
    public String uploadPart(String bucket, String objectKey, String uploadId, int partNumber, InputStream content, long sizeBytes) {
        throw new UnsupportedOperationException("Multipart uploads are not supported by the Local adapter; use the S3-compatible adapter.");
    }

    @Override
    public PutResult completeMultipartUpload(String bucket, String objectKey, String uploadId, List<PartRef> parts) {
        throw new UnsupportedOperationException("Multipart uploads are not supported by the Local adapter; use the S3-compatible adapter.");
    }

    @Override
    public void abortMultipartUpload(String bucket, String objectKey, String uploadId) {
        throw new UnsupportedOperationException("Multipart uploads are not supported by the Local adapter; use the S3-compatible adapter.");
    }

    @Override
    public void deleteObject(String bucket, String objectKey) throws IOException {
        Path target = resolveSafe(bucket, objectKey);
        Files.deleteIfExists(target);
    }

    @Override
    public boolean objectExists(String bucket, String objectKey) {
        return Files.isRegularFile(resolveSafe(bucket, objectKey));
    }

    @Override
    public long objectSize(String bucket, String objectKey) {
        Path target = resolveSafe(bucket, objectKey);
        try {
            return Files.isRegularFile(target) ? Files.size(target) : -1L;
        } catch (IOException e) {
            return -1L;
        }
    }

    @Override
    public String createPresignedUploadPartUrl(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl) {
        throw new UnsupportedOperationException(
                "Presigned multipart uploads not supported by the Local adapter. " +
                "Use POST /api/v1/assets/upload (multipart-through-the-server) instead, " +
                "or switch storage-type to s3 / aliyun_oss.");
    }

    /**
     * Resolves {@code <root>/<bucket>/<objectKey>} while refusing any path
     * that escapes {@link #root} via {@code ..} segments. Prevents
     * path-traversal upload attacks (OWASP A01:2021 Broken Access Control).
     *
     * <p>Public so {@link com.stackrivet.asset.controller.AssetController}'s
     * {@code /local-stream} loopback can reuse the guard. Callers MUST NOT
     * skip this method when constructing a Path under {@link #root}.
     */
    public Path resolveSafe(String bucket, String objectKey) {
        if (bucket == null || bucket.isBlank() || bucket.contains("..") || bucket.contains("/") || bucket.contains("\\")) {
            throw new IllegalArgumentException("Illegal bucket: " + bucket);
        }
        if (objectKey == null || objectKey.isBlank() || objectKey.startsWith("/") || objectKey.contains("..")) {
            throw new IllegalArgumentException("Illegal objectKey: " + objectKey);
        }
        Path candidate = root.resolve(bucket).resolve(objectKey).normalize();
        if (!candidate.startsWith(root)) {
            throw new IllegalArgumentException("Path traversal rejected for objectKey: " + objectKey);
        }
        return candidate;
    }

    public Path getRoot() { return root; }
}
