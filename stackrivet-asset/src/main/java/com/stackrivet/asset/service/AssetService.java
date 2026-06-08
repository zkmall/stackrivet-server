package com.stackrivet.asset.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.asset.dto.AssetQueryRequest;
import com.stackrivet.asset.dto.AssetUploadRequest;
import com.stackrivet.asset.dto.MultipartAbortRequest;
import com.stackrivet.asset.dto.MultipartCompleteRequest;
import com.stackrivet.asset.dto.MultipartInitRequest;
import com.stackrivet.asset.dto.PresignUploadRequest;
import com.stackrivet.asset.entity.AssetEntity;
import com.stackrivet.asset.vo.AssetUploadResponse;
import com.stackrivet.asset.vo.MultipartInitResponse;
import com.stackrivet.asset.vo.PresignUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface AssetService {

    /** happy path. Stamps tenant from {@code TenantContext}, owner from caller. */
    AssetUploadResponse upload(MultipartFile file, AssetUploadRequest request, String callerUserId);

    /**
     * large-file path · step 1: validate the declared metadata, create a {@code pending}
     * asset row, and mint a presigned PUT URL the client uploads to directly.
     */
    PresignUploadResponse presignUpload(PresignUploadRequest request, String callerUserId);

    /**
     * large-file path · step 2: confirm the object was uploaded (and matches the declared
     * size), then flip the asset to {@code active}. Tenant-scoped via the MP interceptor and
     * restricted to the upload's owner ({@code callerUserId}).
     */
    AssetEntity completeUpload(String assetId, String callerUserId);

    /** multipart · init: create a {@code pending} row + a presigned PUT URL per part. */
    MultipartInitResponse initMultipartUpload(MultipartInitRequest request, String callerUserId);

    /** multipart · complete: assemble the parts, verify the object, flip to {@code active}. Owner-only. */
    AssetEntity completeMultipartUpload(String assetId, MultipartCompleteRequest request, String callerUserId);

    /** multipart · abort: discard the backend upload and the pending row. Owner-only. */
    void abortMultipartUpload(String assetId, MultipartAbortRequest request, String callerUserId);

    /** Raw tenant-scoped fetch (no read-access check). Cross-tenant 404. Internal use. */
    AssetEntity getById(String id);

    /** Like {@link #getById} but also runs AssetAccessPolicy for the current caller; a
     *  caller without read access gets 404 (not 403). Use for metadata served to clients. */
    AssetEntity getReadableById(String id);

    /** Tenant filter handled by MP interceptor; additionally scoped to assets the caller
     *  may read (own + public; super-admin sees the whole tenant). */
    Page<AssetEntity> page(AssetQueryRequest query);

    /** runs AssetAccessPolicy then mints a signed URL via the active StorageAdapter. */
    String signedDownloadUrl(String id);

    /** Soft-deletes the row + best-effort removes the underlying storage object inside one Tx. */
    void delete(String id);
}
