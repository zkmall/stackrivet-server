package com.stackrivet.asset.storage.oss;

import com.aliyun.oss.OSS;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.model.AbortMultipartUploadRequest;
import com.aliyun.oss.model.CompleteMultipartUploadRequest;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.InitiateMultipartUploadRequest;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PartETag;
import com.aliyun.oss.model.UploadPartRequest;
import com.stackrivet.asset.storage.StorageAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Native Aliyun OSS {@link StorageAdapter} (aliyun-sdk-oss). Used when
 * {@code storage-type=aliyun_oss}. Prefers the native SDK over the S3-compatibility shim so
 * OSS-specific behaviour (signing, multipart, presigned URLs) is fully supported — the
 * relevant choice since StackRivet's reference deployment runs on Aliyun.
 *
 * <p>For a generic S3 / MinIO backend use {@code storage-type=s3} → the
 * {@code S3CompatibleStorageAdapter} instead.
 */
public class AliyunOssStorageAdapter implements StorageAdapter {

    private static final Logger log = LoggerFactory.getLogger(AliyunOssStorageAdapter.class);

    private final OSS oss;

    public AliyunOssStorageAdapter(OSS oss) {
        this.oss = oss;
    }

    @Override
    public String kind() {
        return "aliyun_oss";
    }

    @Override
    public PutResult putObject(String bucket, String objectKey, InputStream content, long sizeBytes, String mimeType)
            throws IOException {
        DigestInputStream digesting = new DigestInputStream(content, newSha256());
        ObjectMetadata meta = new ObjectMetadata();
        meta.setContentLength(sizeBytes);
        if (mimeType != null && !mimeType.isBlank()) {
            meta.setContentType(mimeType);
        }
        oss.putObject(bucket, objectKey, digesting, meta);
        String sha = HexFormat.of().formatHex(digesting.getMessageDigest().digest());
        log.debug("aliyun_oss putObject ok · bucket={} key={} sha256={} size={}", bucket, objectKey, sha, sizeBytes);
        return new PutResult(bucket, objectKey, sizeBytes, sha);
    }

    @Override
    public String createPresignedUploadUrl(String bucket, String objectKey, Duration ttl, String mimeType) {
        GeneratePresignedUrlRequest req = new GeneratePresignedUrlRequest(bucket, objectKey, HttpMethod.PUT);
        req.setExpiration(expiry(ttl));
        if (mimeType != null && !mimeType.isBlank()) {
            req.setContentType(mimeType);
        }
        return oss.generatePresignedUrl(req).toString();
    }

    @Override
    public String createPresignedDownloadUrl(String bucket, String objectKey, Duration ttl) {
        return oss.generatePresignedUrl(bucket, objectKey, expiry(ttl)).toString();
    }

    @Override
    public String initiateMultipartUpload(String bucket, String objectKey, String mimeType) {
        ObjectMetadata meta = new ObjectMetadata();
        if (mimeType != null && !mimeType.isBlank()) {
            meta.setContentType(mimeType);
        }
        InitiateMultipartUploadRequest req = new InitiateMultipartUploadRequest(bucket, objectKey, meta);
        return oss.initiateMultipartUpload(req).getUploadId();
    }

    @Override
    public String uploadPart(String bucket, String objectKey, String uploadId, int partNumber,
                             InputStream content, long sizeBytes) {
        UploadPartRequest req = new UploadPartRequest();
        req.setBucketName(bucket);
        req.setKey(objectKey);
        req.setUploadId(uploadId);
        req.setPartNumber(partNumber);
        req.setInputStream(content);
        req.setPartSize(sizeBytes);
        return oss.uploadPart(req).getPartETag().getETag();
    }

    @Override
    public PutResult completeMultipartUpload(String bucket, String objectKey, String uploadId, List<PartRef> parts) {
        List<PartETag> partETags = new ArrayList<>(parts.size());
        for (PartRef p : parts) {
            partETags.add(new PartETag(p.partNumber(), p.etag()));
        }
        oss.completeMultipartUpload(new CompleteMultipartUploadRequest(bucket, objectKey, uploadId, partETags));
        return new PutResult(bucket, objectKey, -1L, ""); // multipart ETag is not a whole-object SHA-256
    }

    @Override
    public void abortMultipartUpload(String bucket, String objectKey, String uploadId) {
        oss.abortMultipartUpload(new AbortMultipartUploadRequest(bucket, objectKey, uploadId));
    }

    @Override
    public void deleteObject(String bucket, String objectKey) {
        oss.deleteObject(bucket, objectKey);
    }

    @Override
    public boolean objectExists(String bucket, String objectKey) {
        return oss.doesObjectExist(bucket, objectKey);
    }

    @Override
    public long objectSize(String bucket, String objectKey) {
        if (!oss.doesObjectExist(bucket, objectKey)) {
            return -1L;
        }
        return oss.getObjectMetadata(bucket, objectKey).getContentLength();
    }

    @Override
    public String createPresignedUploadPartUrl(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl) {
        GeneratePresignedUrlRequest req = new GeneratePresignedUrlRequest(bucket, objectKey, HttpMethod.PUT);
        req.setExpiration(expiry(ttl));
        Map<String, String> params = new LinkedHashMap<>();
        params.put("uploadId", uploadId);
        params.put("partNumber", String.valueOf(partNumber));
        req.setQueryParameter(params);
        return oss.generatePresignedUrl(req).toString();
    }

    private static Date expiry(Duration ttl) {
        return new Date(System.currentTimeMillis() + ttl.toMillis());
    }

    private static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
