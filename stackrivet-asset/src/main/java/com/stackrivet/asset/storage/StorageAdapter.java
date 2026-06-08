package com.stackrivet.asset.storage;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;

/**
 * Pluggable storage backend for the Asset Service.
 *
 * <p>The 9-method shape is intentionally aligned with SRS §3.4 so a future
 * S3-compatible or Aliyun OSS adapter is a drop-in replacement. The
 * {@link com.stackrivet.asset.storage.local.LocalStorageAdapter} shipped
 * alongside this interface implements the core operations
 * ({@link #putObject}, {@link #deleteObject}, {@link #objectExists}, plus a
 * Local-flavoured signed URL); the remaining presigned and multipart methods
 * throw {@link UnsupportedOperationException}.
 *
 * <p>Concrete adapters are selected by configuration via
 * {@code com.stackrivet.asset.config.AssetConfig} based on
 * {@code stackrivet.asset.storage-type}. They must:
 * <ul>
 *   <li>Be stateless — every method receives the bucket + key explicitly.</li>
 *   <li>Map third-party SDK exceptions to {@link StorageException} so the
 *       service layer never has to know about AWS / Aliyun classes
 * (Adapter rule).</li>
 *   <li>Honour the {@link #kind()} contract so persistence layers can
 *       record which backend wrote a given row.</li>
 * </ul>
 */
public interface StorageAdapter {

    /** Stable backend identifier used in {@code sr_asset.storage_backend}. */
    String kind();

    /** Write a new object. Idempotent on (bucket, key, sha256). */
    PutResult putObject(String bucket, String objectKey, InputStream content, long sizeBytes, String mimeType) throws IOException;

    /**
     * Create a presigned URL the client can PUT to without going through the
     * application. Required for large-file uploads. The Local adapter
     * does not implement this — see {@link UnsupportedOperationException}.
     */
    String createPresignedUploadUrl(String bucket, String objectKey, Duration ttl, String mimeType);

    /**
     * Create a presigned URL the client can GET to without going through the
     * application. Required. The Local adapter ships a
     * loopback signed-URL implementation that the local controller honours.
     */
    String createPresignedDownloadUrl(String bucket, String objectKey, Duration ttl);

    /** multipart init. Returns the backend's upload id. */
    String initiateMultipartUpload(String bucket, String objectKey, String mimeType);

    /** Upload a single part. Returns the backend's etag/part-id. */
    String uploadPart(String bucket, String objectKey, String uploadId, int partNumber, InputStream content, long sizeBytes) throws IOException;

    /** Finalise a multipart upload. */
    PutResult completeMultipartUpload(String bucket, String objectKey, String uploadId, List<PartRef> parts);

    /** Abort a partial multipart upload. */
    void abortMultipartUpload(String bucket, String objectKey, String uploadId);

    /** Delete the object. Idempotent — missing object MUST NOT throw. */
    void deleteObject(String bucket, String objectKey) throws IOException;

    /** @return true iff the object exists right now. */
    boolean objectExists(String bucket, String objectKey);

    /**
     * @return the stored object's size in bytes, or {@code -1} if the object does not exist.
     * The presigned-upload {@code complete} step uses this to confirm the client actually
     * uploaded and that the stored size matches what was declared. A cheap HEAD on S3 / OSS.
     */
    long objectSize(String bucket, String objectKey);

    /**
     * Create a presigned URL the client can PUT one multipart part to, directly to the backend
     * (client-driven multipart). The Local adapter does not implement this — see
     * {@link UnsupportedOperationException}.
     */
    String createPresignedUploadPartUrl(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl);

    /** Outcome of a successful put — sha256 must match the input hash. */
    record PutResult(String bucket, String objectKey, long sizeBytes, String sha256) {}

    /** Identity for one part inside a multipart upload. */
    record PartRef(int partNumber, String etag) {}

    /**
     * Translates any backend-specific failure into a domain exception that
     * the service / Controller layer can map to a stable error code.
     */
    class StorageException extends RuntimeException {
        public StorageException(String message)              { super(message); }
        public StorageException(String message, Throwable t) { super(message, t); }
    }
}
