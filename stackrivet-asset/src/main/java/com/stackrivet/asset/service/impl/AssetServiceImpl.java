package com.stackrivet.asset.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.asset.dto.AssetQueryRequest;
import com.stackrivet.asset.dto.AssetUploadRequest;
import com.stackrivet.asset.dto.MultipartAbortRequest;
import com.stackrivet.asset.dto.MultipartCompleteRequest;
import com.stackrivet.asset.dto.MultipartInitRequest;
import com.stackrivet.asset.dto.PresignUploadRequest;
import com.stackrivet.asset.entity.AssetEntity;
import com.stackrivet.asset.mapper.AssetMapper;
import com.stackrivet.asset.policy.AssetAccessPolicy;
import com.stackrivet.asset.policy.DefaultAssetAccessPolicy;
import com.stackrivet.asset.policy.UploadPolicy;
import com.stackrivet.asset.service.AssetService;
import com.stackrivet.asset.storage.StorageAdapter;
import com.stackrivet.asset.vo.AssetUploadResponse;
import com.stackrivet.asset.vo.MultipartInitResponse;
import com.stackrivet.asset.vo.PresignUploadResponse;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import com.stackrivet.common.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class AssetServiceImpl implements AssetService {

    private static final Logger log = LoggerFactory.getLogger(AssetServiceImpl.class);

    private final AssetMapper mapper;
    private final StorageAdapter storage;
    private final UploadPolicy uploadPolicy;
    private final AssetAccessPolicy accessPolicy;
    private final AssetProperties properties;
    private final IdGenerator idGenerator;

    public AssetServiceImpl(AssetMapper mapper,
                            StorageAdapter storage,
                            UploadPolicy uploadPolicy,
                            AssetAccessPolicy accessPolicy,
                            AssetProperties properties,
                            IdGenerator idGenerator) {
        this.mapper = mapper;
        this.storage = storage;
        this.uploadPolicy = uploadPolicy;
        this.accessPolicy = accessPolicy;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    // Not @Transactional: the only DB write is a single insert, and the storage
    // PUT is non-transactional anyway (a DB rollback could not undo it). Keeping
    // the network PUT out of a transaction means it never holds a pooled
    // connection; orphaned objects from a failed insert are compensated explicitly.
    @Override
    public AssetUploadResponse upload(MultipartFile file, AssetUploadRequest request, String callerUserId) {
        String ext = uploadPolicy.accept(file);   // throws on policy violation
        String tenantId = TenantContext.required();
        String bucket = request.resolvedBucket(properties.getDefaultBucket());
        if (!properties.effectiveAllowedBuckets().contains(bucket)) {
            throw new BusinessException(ErrorCode.ASSET_BUCKET_FORBIDDEN_400, bucket);
        }

        String assetId = idGenerator.newId("A");
        String objectKey = buildObjectKey(tenantId, assetId, ext);

        StorageAdapter.PutResult put;
        try {
            put = storage.putObject(bucket, objectKey,
                    file.getInputStream(), file.getSize(), file.getContentType());
        } catch (IOException e) {
            log.warn("asset upload failed · bucket={} key={} cause={}", bucket, objectKey, e.getMessage());
            throw new BusinessException(ErrorCode.ASSET_STORAGE_WRITE_500);
        }

        AssetEntity entity = new AssetEntity();
        entity.setId(assetId);
        entity.setTenantId(tenantId);
        entity.setOwnerId(callerUserId);
        entity.setStorageBackend(storage.kind());
        entity.setBucket(bucket);
        entity.setObjectKey(objectKey);
        entity.setOriginalName(file.getOriginalFilename());
        entity.setMimeType(file.getContentType());
        entity.setExtension(ext);
        entity.setSizeBytes(put.sizeBytes());
        entity.setSha256(put.sha256());
        entity.setVisibility(request.resolvedVisibility());
        entity.setBizType(request.bizType());
        entity.setRefId(request.refId());
        entity.setStatus("active");
        try {
            mapper.insert(entity);
        } catch (RuntimeException e) {
            // Object is already stored but the row failed to persist — delete the
            // orphan (best effort) so a failed upload leaves nothing behind.
            bestEffortDeleteObject(bucket, objectKey, "upload row insert failed");
            throw e;
        }

        String signedUrl = storage.createPresignedDownloadUrl(
                bucket, objectKey, Duration.ofSeconds(properties.getSignedUrlTtl()));
        return new AssetUploadResponse(assetId, signedUrl, properties.getSignedUrlTtl());
    }

    @Override
    public AssetEntity getById(String id) {
        AssetEntity entity = mapper.selectById(id);
        if (entity == null) {
            // Cross-tenant rows are filtered out by the MP tenant interceptor; treat as
            // "doesn't exist" so we don't leak the existence of foreign-tenant rows.
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        return entity;
    }

    @Override
    public AssetEntity getReadableById(String id) {
        AssetEntity entity = getById(id);
        if (!accessPolicy.canRead(entity, currentCallerId(), currentAuthorities())) {
            // 404 not 403: a caller without read access must not learn the row exists.
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        return entity;
    }

    @Override
    public Page<AssetEntity> page(AssetQueryRequest q) {
        Page<AssetEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<AssetEntity> w = Wrappers.lambdaQuery();
        if (q.bizType() != null && !q.bizType().isBlank()) {
            w.eq(AssetEntity::getBizType, q.bizType());
        }
        if (q.refId() != null && !q.refId().isBlank()) {
            w.eq(AssetEntity::getRefId, q.refId());
        }
        if (q.mimeType() != null && !q.mimeType().isBlank()) {
            w.eq(AssetEntity::getMimeType, q.mimeType());
        }
        // Read scope: a non-admin caller sees only their own assets + public ones, so the
        // metadata listing stays consistent with AssetAccessPolicy.canRead — a holder of
        // asset:asset:list who is neither owner nor super-admin must not see a private
        // asset's ownerId/bucket/objectKey. A super-admin sees the whole tenant.
        if (!currentCallerIsSuperAdmin()) {
            String caller = currentCallerId();
            w.and(s -> s.eq(AssetEntity::getOwnerId, caller)
                    .or().eq(AssetEntity::getVisibility, "public"));
        }
        w.orderByDesc(AssetEntity::getCreatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public String signedDownloadUrl(String id) {
        AssetEntity entity = getReadableById(id);
        return storage.createPresignedDownloadUrl(
                entity.getBucket(), entity.getObjectKey(),
                Duration.ofSeconds(properties.getSignedUrlTtl()));
    }

    /** Current caller's user id from the security context, or {@code null} if unauthenticated. */
    private String currentCallerId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;
        Object principal = auth.getPrincipal();
        return (principal instanceof AuthenticatedUserPrincipal p) ? p.userId() : auth.getName();
    }

    private Collection<? extends GrantedAuthority> currentAuthorities() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? Collections.emptyList() : auth.getAuthorities();
    }

    /** True when the caller carries the super-admin authority that AssetAccessPolicy honours. */
    private boolean currentCallerIsSuperAdmin() {
        for (GrantedAuthority a : currentAuthorities()) {
            if (DefaultAssetAccessPolicy.SUPER_ADMIN_AUTHORITY.equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    // Not @Transactional: a single soft-delete write that must not hold a
    // connection across the network deleteObject. The row is soft-deleted FIRST
    // (the authoritative, user-visible action), then the object is removed
    // best-effort — a failed object delete leaves a harmless orphan for OPS to
    // sweep, never a row pointing at a deleted object.
    @Override
    public void delete(String id) {
        AssetEntity entity = getById(id);    // tenant-scoped via MP interceptor
        mapper.deleteById(id);               // @TableLogic toggles deleted=1, deleted_at = NOW()
        try {
            storage.deleteObject(entity.getBucket(), entity.getObjectKey());
        } catch (IOException e) {
            // Row is already gone from reader queries; OPS can sweep the orphan object later.
            log.warn("asset storage delete failed after soft-delete · id={} cause={}",
                    id, e.getMessage());
        }
    }

    // ───────────────────────── · large-file presigned / multipart upload ─────────────────────────

    @Override
    public PresignUploadResponse presignUpload(PresignUploadRequest request, String callerUserId) {
        String ext = uploadPolicy.validate(request.filename(), request.contentType(), request.sizeBytes());
        String tenantId = TenantContext.required();
        String bucket = resolveAndCheckBucket(request.resolvedBucket(properties.getDefaultBucket()));
        String assetId = idGenerator.newId("A");
        String objectKey = buildObjectKey(tenantId, assetId, ext);
        long ttl = properties.getSignedUrlTtl();

        String uploadUrl;
        try {
            uploadUrl = storage.createPresignedUploadUrl(bucket, objectKey, Duration.ofSeconds(ttl), request.contentType());
        } catch (UnsupportedOperationException e) {
            throw new BusinessException(ErrorCode.ASSET_PRESIGN_UNSUPPORTED_400);
        }

        AssetEntity entity = newPendingAsset(assetId, tenantId, callerUserId, bucket, objectKey,
                request.filename(), request.contentType(), ext, request.sizeBytes(),
                request.resolvedVisibility(), request.bizType(), request.refId());
        mapper.insert(entity);

        // The presigned PUT signs Content-Type, so the client MUST echo it on the upload.
        return new PresignUploadResponse(assetId, uploadUrl, Map.of("Content-Type", request.contentType()), ttl);
    }

    // Not @Transactional: a single updateById after a read; the storage size/verify
    // calls must not hold a pooled connection. Re-runnable on failure (idempotent).
    @Override
    public AssetEntity completeUpload(String assetId, String callerUserId) {
        AssetEntity entity = requirePendingAsset(assetId, callerUserId);
        long actual = storage.objectSize(entity.getBucket(), entity.getObjectKey());
        if (actual < 0) {
            throw new BusinessException(ErrorCode.ASSET_OBJECT_MISSING_409);
        }
        Long declared = entity.getSizeBytes();
        if (declared != null && declared > 0 && actual != declared) {
            throw new BusinessException(ErrorCode.ASSET_SIZE_MISMATCH_400, actual, declared);
        }
        // Conditional flip pending -> active: a concurrent complete/abort that already left
        // the pending state must not be overwritten (no "DB aborted but service returns active").
        if (mapper.activateIfPending(assetId, callerUserId, actual, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.ASSET_UPLOAD_NOT_PENDING_409, assetId);
        }
        entity.setSizeBytes(actual);
        entity.setStatus("active");
        return entity;
    }

    // Not @Transactional: the network initiate/presign calls must not hold a pooled
    // connection; a dangling backend upload from a failed insert is compensated.
    @Override
    public MultipartInitResponse initMultipartUpload(MultipartInitRequest request, String callerUserId) {
        String ext = uploadPolicy.validate(request.filename(), request.contentType(), request.sizeBytes());
        String tenantId = TenantContext.required();
        String bucket = resolveAndCheckBucket(request.resolvedBucket(properties.getDefaultBucket()));
        String assetId = idGenerator.newId("A");
        String objectKey = buildObjectKey(tenantId, assetId, ext);
        long ttl = properties.getSignedUrlTtl();

        String uploadId;
        List<MultipartInitResponse.PartUrl> parts = new ArrayList<>(request.partCount());
        try {
            uploadId = storage.initiateMultipartUpload(bucket, objectKey, request.contentType());
            for (int p = 1; p <= request.partCount(); p++) {
                parts.add(new MultipartInitResponse.PartUrl(p,
                        storage.createPresignedUploadPartUrl(bucket, objectKey, uploadId, p, Duration.ofSeconds(ttl))));
            }
        } catch (UnsupportedOperationException e) {
            throw new BusinessException(ErrorCode.ASSET_PRESIGN_UNSUPPORTED_400);
        }

        AssetEntity entity = newPendingAsset(assetId, tenantId, callerUserId, bucket, objectKey,
                request.filename(), request.contentType(), ext, request.sizeBytes(),
                request.resolvedVisibility(), request.bizType(), request.refId());
        try {
            mapper.insert(entity);
        } catch (RuntimeException e) {
            // The backend multipart upload was initiated but the pending row failed
            // to persist — abort it (best effort) so the provider does not bill for a
            // dangling incomplete upload.
            try {
                storage.abortMultipartUpload(bucket, objectKey, uploadId);
            } catch (RuntimeException suppressed) {
                log.warn("multipart abort after init-row insert failure also failed · key={} cause={}",
                        objectKey, suppressed.getMessage());
            }
            throw e;
        }

        return new MultipartInitResponse(assetId, uploadId, parts, ttl);
    }

    // Not @Transactional: single updateById after the network assemble/verify; those
    // S3/OSS calls must not hold a pooled connection. Re-runnable on failure.
    @Override
    public AssetEntity completeMultipartUpload(String assetId, MultipartCompleteRequest request, String callerUserId) {
        AssetEntity entity = requirePendingAsset(assetId, callerUserId);
        List<StorageAdapter.PartRef> partRefs = request.parts().stream()
                .map(p -> new StorageAdapter.PartRef(p.partNumber(), p.etag()))
                .toList();
        try {
            storage.completeMultipartUpload(entity.getBucket(), entity.getObjectKey(), request.uploadId(), partRefs);
        } catch (UnsupportedOperationException e) {
            throw new BusinessException(ErrorCode.ASSET_PRESIGN_UNSUPPORTED_400);
        }
        long actual = storage.objectSize(entity.getBucket(), entity.getObjectKey());
        if (actual < 0) {
            throw new BusinessException(ErrorCode.ASSET_OBJECT_MISSING_409);
        }
        // Multipart part sizes vary, so we record the actual assembled size rather than comparing
        // to the declared estimate.
        // Conditional flip pending -> active (race-safe: a concurrent abort/complete cannot be
        // overwritten — see activateIfPending).
        if (mapper.activateIfPending(assetId, callerUserId, actual, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.ASSET_UPLOAD_NOT_PENDING_409, assetId);
        }
        entity.setSizeBytes(actual);
        entity.setStatus("active");
        return entity;
    }

    // Not @Transactional: the network abort precedes a single deleteById and must
    // not hold a pooled connection.
    @Override
    public void abortMultipartUpload(String assetId, MultipartAbortRequest request, String callerUserId) {
        AssetEntity entity = requirePendingAsset(assetId, callerUserId);
        try {
            storage.abortMultipartUpload(entity.getBucket(), entity.getObjectKey(), request.uploadId());
        } catch (UnsupportedOperationException e) {
            throw new BusinessException(ErrorCode.ASSET_PRESIGN_UNSUPPORTED_400);
        }
        // Conditional soft-delete: only discard a still-pending row. If a concurrent complete
        // already flipped it to active, this abort must not soft-delete the now-active asset.
        if (mapper.softDeleteIfPending(assetId, callerUserId, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.ASSET_UPLOAD_NOT_PENDING_409, assetId);
        }
    }

    /** Deletes a storage object, swallowing+logging any failure (orphan-cleanup compensation). */
    private void bestEffortDeleteObject(String bucket, String objectKey, String reason) {
        try {
            storage.deleteObject(bucket, objectKey);
        } catch (Exception e) {
            log.warn("orphan object cleanup failed ({}) · bucket={} key={} cause={}",
                    reason, bucket, objectKey, e.getMessage());
        }
    }

    private String resolveAndCheckBucket(String bucket) {
        if (!properties.effectiveAllowedBuckets().contains(bucket)) {
            throw new BusinessException(ErrorCode.ASSET_BUCKET_FORBIDDEN_400, bucket);
        }
        return bucket;
    }

    /**
     * Object-key scheme: {@code <tenantId>/<yyyy>/<MM>/<assetId>.<ext-or-"bin">}. The assetId is used
     * (not sha256) so distinct uploads stay distinct rows and the key is predictable from the entity
     * alone.
     */
    private static String buildObjectKey(String tenantId, String assetId, String ext) {
        LocalDate today = LocalDate.now();
        String suffix = (ext == null || ext.isBlank()) ? "bin" : ext;
        return String.format("%s/%s/%s/%s.%s",
                tenantId,
                today.format(DateTimeFormatter.ofPattern("yyyy")),
                today.format(DateTimeFormatter.ofPattern("MM")),
                assetId, suffix);
    }

    /** A {@code pending} asset row: the bytes are uploaded directly by the client; sha256 is unknown. */
    private AssetEntity newPendingAsset(String assetId, String tenantId, String ownerId, String bucket,
                                        String objectKey, String originalName, String mimeType, String ext,
                                        long declaredSize, String visibility, String bizType, String refId) {
        AssetEntity entity = new AssetEntity();
        entity.setId(assetId);
        entity.setTenantId(tenantId);
        entity.setOwnerId(ownerId);
        entity.setStorageBackend(storage.kind());
        entity.setBucket(bucket);
        entity.setObjectKey(objectKey);
        entity.setOriginalName(originalName);
        entity.setMimeType(mimeType);
        entity.setExtension(ext);
        entity.setSizeBytes(declaredSize);     // declared; overwritten with the real size on complete
        entity.setSha256("");                  // unknown — server never streams the presigned bytes (sha256 is NOT NULL)
        entity.setVisibility(visibility);
        entity.setBizType(bizType);
        entity.setRefId(refId);
        entity.setStatus("pending");
        return entity;
    }

    private AssetEntity requirePendingAsset(String assetId, String callerUserId) {
        AssetEntity entity = mapper.selectById(assetId);   // tenant-scoped by the MP interceptor
        if (entity == null) {
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        // Only the user who started the upload may complete/abort it. Reported as 404
        // (not 403), the same response as a missing asset, and checked before the
        // pending-status check so that response stays uniform either way.
        if (callerUserId == null || !callerUserId.equals(entity.getOwnerId())) {
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        if (!"pending".equals(entity.getStatus())) {
            throw new BusinessException(ErrorCode.ASSET_UPLOAD_NOT_PENDING_409, assetId);
        }
        return entity;
    }
}
