package com.stackrivet.asset.storage.s3;

import com.stackrivet.asset.storage.StorageAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.UploadPartPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * S3-compatible {@link StorageAdapter} backed by the AWS SDK v2.
 *
 * <p>One adapter covers <b>AWS S3 and MinIO</b> via {@code storage-type=s3}: the difference
 * is purely configuration ({@code endpoint} + {@code pathStyleAccess}). Aliyun OSS has its own
 * native {@code AliyunOssStorageAdapter} ({@code storage-type=aliyun_oss}). {@link #kind()}
 * echoes the configured {@code storage-type} ({@code s3}) so audit + diagnostics show which
 * backend is live. Unlike the Local adapter, this implements the full contract — presigned
 * upload/download and multipart — natively.
 *
 * <p>The SHA-256 in {@link PutResult} is computed by streaming the upload through a
 * {@link DigestInputStream}, so it is captured during transfer without buffering the whole
 * object in memory. (Caveat: if the SDK had to retry a streaming PUT it would re-read a spent
 * stream; the service layer treats a failed PUT as a hard error rather than relying on SDK
 * stream-retry, which matches the Local adapter's single-pass behaviour.)
 */
public class S3CompatibleStorageAdapter implements StorageAdapter {

    private static final Logger log = LoggerFactory.getLogger(S3CompatibleStorageAdapter.class);

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String kind;

    public S3CompatibleStorageAdapter(S3Client s3, S3Presigner presigner, String kind) {
        this.s3 = s3;
        this.presigner = presigner;
        this.kind = kind;
    }

    @Override
    public String kind() {
        return kind;
    }

    @Override
    public PutResult putObject(String bucket, String objectKey, InputStream content, long sizeBytes, String mimeType)
            throws IOException {
        DigestInputStream digesting = new DigestInputStream(content, newSha256());
        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(bucket).key(objectKey)
                .contentType(mimeType)
                .contentLength(sizeBytes)
                .build();
        try {
            s3.putObject(req, RequestBody.fromInputStream(digesting, sizeBytes));
        } catch (S3Exception e) {
            throw new StorageException("S3 putObject failed · bucket=" + bucket + " key=" + objectKey, e);
        }
        String sha = HexFormat.of().formatHex(digesting.getMessageDigest().digest());
        log.debug("{} putObject ok · bucket={} key={} sha256={} size={}", kind, bucket, objectKey, sha, sizeBytes);
        return new PutResult(bucket, objectKey, sizeBytes, sha);
    }

    @Override
    public String createPresignedUploadUrl(String bucket, String objectKey, Duration ttl, String mimeType) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket).key(objectKey).contentType(mimeType).build();
        PutObjectPresignRequest presign = PutObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .putObjectRequest(put)
                .build();
        return presigner.presignPutObject(presign).url().toString();
    }

    @Override
    public String createPresignedDownloadUrl(String bucket, String objectKey, Duration ttl) {
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(objectKey).build();
        GetObjectPresignRequest presign = GetObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .getObjectRequest(get)
                .build();
        return presigner.presignGetObject(presign).url().toString();
    }

    @Override
    public String initiateMultipartUpload(String bucket, String objectKey, String mimeType) {
        CreateMultipartUploadResponse resp = s3.createMultipartUpload(CreateMultipartUploadRequest.builder()
                .bucket(bucket).key(objectKey).contentType(mimeType).build());
        return resp.uploadId();
    }

    @Override
    public String uploadPart(String bucket, String objectKey, String uploadId, int partNumber,
                             InputStream content, long sizeBytes) throws IOException {
        UploadPartRequest req = UploadPartRequest.builder()
                .bucket(bucket).key(objectKey).uploadId(uploadId).partNumber(partNumber).build();
        try {
            return s3.uploadPart(req, RequestBody.fromInputStream(content, sizeBytes)).eTag();
        } catch (S3Exception e) {
            throw new StorageException("S3 uploadPart failed · key=" + objectKey + " part=" + partNumber, e);
        }
    }

    @Override
    public PutResult completeMultipartUpload(String bucket, String objectKey, String uploadId, List<PartRef> parts) {
        List<CompletedPart> completed = new ArrayList<>(parts.size());
        for (PartRef p : parts) {
            completed.add(CompletedPart.builder().partNumber(p.partNumber()).eTag(p.etag()).build());
        }
        s3.completeMultipartUpload(CompleteMultipartUploadRequest.builder()
                .bucket(bucket).key(objectKey).uploadId(uploadId)
                .multipartUpload(CompletedMultipartUpload.builder().parts(completed).build())
                .build());
        // Multipart ETag is not a whole-object SHA-256; sha is left empty (the service computed
        // per-part integrity during upload). size is unknown here without a head call.
        return new PutResult(bucket, objectKey, -1L, "");
    }

    @Override
    public void abortMultipartUpload(String bucket, String objectKey, String uploadId) {
        s3.abortMultipartUpload(AbortMultipartUploadRequest.builder()
                .bucket(bucket).key(objectKey).uploadId(uploadId).build());
    }

    @Override
    public void deleteObject(String bucket, String objectKey) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(objectKey).build());
    }

    @Override
    public boolean objectExists(String bucket, String objectKey) {
        try {
            s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(objectKey).build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    @Override
    public long objectSize(String bucket, String objectKey) {
        try {
            return s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(objectKey).build()).contentLength();
        } catch (NoSuchKeyException e) {
            return -1L;
        }
    }

    @Override
    public String createPresignedUploadPartUrl(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl) {
        UploadPartRequest part = UploadPartRequest.builder()
                .bucket(bucket).key(objectKey).uploadId(uploadId).partNumber(partNumber).build();
        UploadPartPresignRequest presign = UploadPartPresignRequest.builder()
                .signatureDuration(ttl)
                .uploadPartRequest(part)
                .build();
        return presigner.presignUploadPart(presign).url().toString();
    }

    private static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e); // guaranteed on JDK 21
        }
    }
}
