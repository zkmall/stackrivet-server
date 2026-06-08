package com.stackrivet.asset.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Configuration for the Asset Service. Sourced from {@code stackrivet.asset.*}
 * in application.yml; OPS can tighten the upload policy without redeploying.
 *
 * <p>Defaults are dev-safe but deliberately not production-ready:
 * {@link Local#root} writes to {@code ./asset-data} which is fine for the
 * Local adapter inside a single dev container but useless on a multi-node
 * deployment — switch to the S3 or Aliyun OSS adapter for those.
 */
@ConfigurationProperties(prefix = "stackrivet.asset")
public class AssetProperties {

    /** Dev-only HMAC secret for local loopback download URLs. Production profiles must override it. */
    public static final String DEV_DEFAULT_LOCAL_URL_SECRET =
            "stackrivet-local-asset-url-dev-secret-change-me";

    /** Minimum UTF-8 byte length for local loopback URL HMAC secrets in production-class profiles. */
    public static final int MIN_LOCAL_URL_SECRET_BYTES = 32;

    /** {@code local | s3 | aliyun_oss}; matches the {@code StorageAdapter#kind()} value. */
    private String storageType = "local";

    /** Max accepted file size on the upload endpoint (default 100 MB; matches application.yml). */
    private long maxFileSize = 104_857_600L;

    /** TTL of every signed URL the service mints (default 300 s = 5 min). */
    private long signedUrlTtl = 300L;

    /** MIME-type whitelist. Empty = accept anything (NOT recommended outside dev). */
    private Set<String> allowedMimeTypes = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp",
            "application/pdf",
            "text/plain", "text/csv",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", // xlsx
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" // docx
    );

    /** Extension whitelist (lowercase, no dot). Empty = accept anything. */
    private Set<String> allowedExtensions = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "pdf", "txt", "csv", "xlsx", "docx"
    );

    /** Buckets the application is allowed to write to. For the Local adapter this is the directory name only. */
    private List<String> allowedBuckets = List.of("default");

    /**
     * Bucket an upload lands in when the request omits the {@code bucket} field
     * ({@link com.stackrivet.asset.dto.AssetUploadRequest#resolvedBucket(String)}).
     * Defaults to {@code "default"} — fine for the Local adapter (a directory name),
     * but for an object store this MUST be a real existing bucket or the very first
     * upload fails. Wired in application.yml from {@code STACKRIVET_ASSET_DEFAULT_BUCKET}
     * (or the per-backend {@code STACKRIVET_S3_BUCKET} / {@code STACKRIVET_ALIYUN_OSS_BUCKET}).
     * Always writable: {@link #effectiveAllowedBuckets()} unions it onto
     * {@link #allowedBuckets} so OPS need not list it twice.
     */
    private String defaultBucket = "default";

    private final Local local = new Local();
    private final S3 s3 = new S3();

    public static class Local {
        /** Filesystem root for the LocalStorageAdapter. Created on demand. */
        private String root = "./asset-data";

        /**
         * HMAC secret used to sign the Local adapter's loopback download URL
         * ({@code stackrivet-local://...&sig=...}). The signature is the credential
         * the {@code /local-stream} endpoint validates instead of a bearer header, so
         * a {@code window.open} download works AND a forged/extended URL is rejected.
         * <p>
         * The Local adapter is a dev/quickstart backend (production uses S3/Aliyun OSS,
         * which never hit {@code /local-stream}); the default below keeps quickstart
         * working. Any deployment that actually runs {@code storage-type=local} should
         * set {@code STACKRIVET_ASSET_LOCAL_URL_SECRET} to a random value (≥ 32 bytes).
         */
        private String urlSecret = DEV_DEFAULT_LOCAL_URL_SECRET;

        public String getRoot()                    { return root; }
        public void setRoot(String root)           { this.root = root; }
        public String getUrlSecret()               { return urlSecret; }
        public void setUrlSecret(String urlSecret) { this.urlSecret = urlSecret; }
    }

    /**
     * S3-compatible backend config (used when {@code storage-type} is {@code s3} or
     * {@code aliyun_oss}). For MinIO / Aliyun OSS set {@code endpoint} + keep
     * {@code path-style-access=true}; for real AWS S3 leave {@code endpoint} empty.
     */
    public static class S3 {
        /** Service endpoint. Empty = AWS default. Set for MinIO / Aliyun OSS (e.g. https://oss-cn-hangzhou.aliyuncs.com). */
        private String endpoint = "";
        /** Region id (OSS/MinIO accept any valid id, e.g. us-east-1 / oss-cn-hangzhou). */
        private String region = "us-east-1";
        private String accessKeyId = "";
        private String secretAccessKey = "";
        /** Path-style addressing. true for MinIO / Aliyun OSS; false for AWS S3 virtual-hosted. */
        private boolean pathStyleAccess = true;

        public String getEndpoint()                    { return endpoint; }
        public void setEndpoint(String endpoint)       { this.endpoint = endpoint; }
        public String getRegion()                      { return region; }
        public void setRegion(String region)           { this.region = region; }
        public String getAccessKeyId()                 { return accessKeyId; }
        public void setAccessKeyId(String accessKeyId) { this.accessKeyId = accessKeyId; }
        public String getSecretAccessKey()             { return secretAccessKey; }
        public void setSecretAccessKey(String s)       { this.secretAccessKey = s; }
        public boolean isPathStyleAccess()             { return pathStyleAccess; }
        public void setPathStyleAccess(boolean p)      { this.pathStyleAccess = p; }
    }

    public String getStorageType()                                 { return storageType; }
    public void setStorageType(String storageType)                 { this.storageType = storageType; }
    public long getMaxFileSize()                                   { return maxFileSize; }
    public void setMaxFileSize(long maxFileSize)                   { this.maxFileSize = maxFileSize; }
    public long getSignedUrlTtl()                                  { return signedUrlTtl; }
    public void setSignedUrlTtl(long signedUrlTtl)                 { this.signedUrlTtl = signedUrlTtl; }
    public Set<String> getAllowedMimeTypes()                       { return allowedMimeTypes; }
    public void setAllowedMimeTypes(Set<String> allowedMimeTypes)  { this.allowedMimeTypes = allowedMimeTypes; }
    public Set<String> getAllowedExtensions()                      { return allowedExtensions; }
    public void setAllowedExtensions(Set<String> allowedExtensions){ this.allowedExtensions = allowedExtensions; }
    public List<String> getAllowedBuckets()                        { return allowedBuckets; }
    public void setAllowedBuckets(List<String> allowedBuckets)     { this.allowedBuckets = allowedBuckets; }
    public String getDefaultBucket()                               { return defaultBucket; }
    public void setDefaultBucket(String defaultBucket)             { this.defaultBucket = defaultBucket; }
    public Local getLocal()                                        { return local; }
    public S3 getS3()                                              { return s3; }

    /**
     * {@link #allowedBuckets} plus {@link #defaultBucket}. The default bucket is always
     * writable without OPS having to add it to the allow-list — otherwise a deployer who
     * only sets {@code default-bucket} would still hit {@code ASSET_BUCKET_FORBIDDEN_400}
     * on the very first upload.
     */
    public List<String> effectiveAllowedBuckets() {
        if (allowedBuckets.contains(defaultBucket)) {
            return allowedBuckets;
        }
        List<String> merged = new ArrayList<>(allowedBuckets.size() + 1);
        merged.addAll(allowedBuckets);
        merged.add(defaultBucket);
        return List.copyOf(merged);
    }
}
