package com.stackrivet.asset.controller;

import com.stackrivet.asset.dto.AssetQueryRequest;
import com.stackrivet.asset.dto.AssetUploadRequest;
import com.stackrivet.asset.dto.MultipartAbortRequest;
import com.stackrivet.asset.dto.MultipartCompleteRequest;
import com.stackrivet.asset.dto.MultipartInitRequest;
import com.stackrivet.asset.dto.PresignUploadRequest;
import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.asset.service.AssetService;
import com.stackrivet.asset.storage.StorageAdapter;
import com.stackrivet.asset.storage.local.LocalStorageAdapter;
import com.stackrivet.asset.vo.AssetCapabilitiesResponse;
import com.stackrivet.asset.vo.AssetResponse;
import com.stackrivet.asset.vo.AssetSignedUrlResponse;
import com.stackrivet.asset.vo.AssetUploadResponse;
import com.stackrivet.asset.vo.MultipartInitResponse;
import com.stackrivet.asset.vo.PresignUploadResponse;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Asset Service · {@code /api/v1/assets}.
 *
 * <p>Permission tokens: {@code asset:asset:{list,create,delete}}. The signed-URL
 * download endpoint reuses {@code asset:asset:list} since access enforcement
 * happens inside the service via {@link com.stackrivet.asset.policy.AssetAccessPolicy}.
 *
 * <p>{@code download} returns the signed URL inside the unified R envelope —
 * the client follows it explicitly in a second request, which keeps traceId
 * + error-code consistency and avoids leaking the unified-envelope contract
 * via a Spring {@code ResponseEntity} (also keeps ArchUnit happy: the
 * "Entity"-suffix rule would otherwise false-positive on
 * {@code ResponseEntity}).
 *
 * <p>The Local-adapter raw-bytes endpoint at the end of this class
 * ({@code GET /api/v1/assets/local-stream/{...}}) is intentionally NOT in the
 * spec — it is the loopback that the Local adapter's signed URL resolves to.
 * It validates the embedded {@code expiresAt} query and refuses to stream
 * after the TTL has elapsed.
 */
@Tag(name = "Assets")
@RestController
@RequestMapping("/api/v1/assets")
public class AssetController {

    private final AssetService assetService;
    private final StorageAdapter storage;
    private final AssetProperties properties;

    public AssetController(AssetService assetService, StorageAdapter storage, AssetProperties properties) {
        this.assetService = assetService;
        this.storage = storage;
        this.properties = properties;
    }

    @Operation(summary = "Active storage capabilities · drives client upload routing (transit / presigned / multipart)")
    @GetMapping("/capabilities")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<AssetCapabilitiesResponse> capabilities() {
        // Presigned direct + multipart are implemented by the S3 / Aliyun OSS adapters only;
        // the Local adapter throws UnsupportedOperationException for both (PRD §1.5). Deriving
        // from kind() keeps a single source of truth and avoids advertising a path that 400s.
        boolean directUpload = !"local".equals(storage.kind());
        return R.ok(new AssetCapabilitiesResponse(
                storage.kind(), properties.getMaxFileSize(), directUpload, directUpload));
    }

    @Operation(summary = "Upload a file (multipart/form-data)")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<AssetUploadResponse> upload(
            @RequestPart("file") MultipartFile file,
            @ModelAttribute AssetUploadRequest request) {
        return R.ok(assetService.upload(file, request, currentUserId()));
    }

    @Operation(summary = "Presign a large-file upload (single PUT) · step 1")
    @PostMapping("/presign-upload")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<PresignUploadResponse> presignUpload(@Valid @RequestBody PresignUploadRequest request) {
        return R.ok(assetService.presignUpload(request, currentUserId()));
    }

    @Operation(summary = "Complete a presigned upload (verify object + flip active) · step 2")
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<AssetResponse> complete(@PathVariable String id) {
        return R.ok(AssetResponse.from(assetService.completeUpload(id, currentUserId())));
    }

    @Operation(summary = "Init a client-driven multipart upload (presigned part URLs)")
    @PostMapping("/multipart")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<MultipartInitResponse> initMultipart(@Valid @RequestBody MultipartInitRequest request) {
        return R.ok(assetService.initMultipartUpload(request, currentUserId()));
    }

    @Operation(summary = "Complete a multipart upload")
    @PostMapping("/{id}/multipart/complete")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<AssetResponse> completeMultipart(@PathVariable String id,
                                              @Valid @RequestBody MultipartCompleteRequest request) {
        return R.ok(AssetResponse.from(assetService.completeMultipartUpload(id, request, currentUserId())));
    }

    @Operation(summary = "Abort a multipart upload (discard backend upload + pending row)")
    @PostMapping("/{id}/multipart/abort")
    @PreAuthorize("hasAuthority('asset:asset:create')")
    public R<Void> abortMultipart(@PathVariable String id, @Valid @RequestBody MultipartAbortRequest request) {
        assetService.abortMultipartUpload(id, request, currentUserId());
        return R.ok();
    }

    /**
     * Extracts the user id (e.g. {@code U000000001}) from the
     * current {@link AuthenticatedUserPrincipal}. Falls back to
     * {@code auth.getName()} when the principal is something else (test
     * fixtures, anonymous filter chain), returning {@code null} when
     * there is no authentication at all so the caller can decide how to
     * handle the unauthenticated branch.
     */
    static String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;
        Object principal = auth.getPrincipal();
        if (principal instanceof AuthenticatedUserPrincipal p) {
            return p.userId();
        }
        return auth.getName();
    }

    @Operation(summary = "List the caller's tenant's assets (paginated)")
    @GetMapping
    @PreAuthorize("hasAuthority('asset:asset:list')")
    public R<PageR<AssetResponse>> list(@ModelAttribute AssetQueryRequest query) {
        var page = assetService.page(query);
        return R.ok(PageR.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize(), AssetResponse::from));
    }

    @Operation(summary = "Asset metadata · cross-tenant fetch returns 404 not 403")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('asset:asset:list')")
    public R<AssetResponse> get(@PathVariable String id) {
        return R.ok(AssetResponse.from(assetService.getReadableById(id)));
    }

    @Operation(summary = "Signed-URL download · auth gate runs first")
    @GetMapping("/{id}/download")
    @PreAuthorize("hasAuthority('asset:asset:list')")
    public R<AssetSignedUrlResponse> download(@PathVariable String id) {
        String signedUrl = assetService.signedDownloadUrl(id);
        return R.ok(new AssetSignedUrlResponse(signedUrl, extractTtl(signedUrl)));
    }

    @Operation(summary = "Soft-delete an asset · removes underlying storage object too")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('asset:asset:delete')")
    public R<Void> delete(@PathVariable String id) {
        assetService.delete(id);
        return R.ok();
    }

    /**
     * Loopback endpoint the {@link LocalStorageAdapter}'s signed URL resolves to.
     * Not in the spec — purely an in-process bytes stream. Adapters that
     * don't loop back (S3 / Aliyun OSS) never trigger this path because
     * their signed URLs point at the object-store host directly.
     *
     * <p>The URL the adapter mints looks like
     * {@code stackrivet-local://<bucket>/<objectKey>?expiresAt=<epochSec>};
     * the admin-ui rewrites the scheme to a real HTTP path against this
     * controller before issuing the second request.
     */
    @Operation(summary = "Local-adapter raw-bytes stream (not in spec; HMAC-signed loopback for signed URLs)")
    @GetMapping(value = "/local-stream/{bucket}/**", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @PreAuthorize("permitAll()")
    public Resource localStream(
            @PathVariable String bucket,
            @RequestParam("expiresAt") long expiresAt,
            @RequestParam(value = "sig", required = false) String sig,
            HttpServletRequest request) {
        // Authentication is by the HMAC signature in the URL, not a bearer header, so a
        // browser window.open download works. The signature is minted only after
        // AssetServiceImpl.signedDownloadUrl runs accessPolicy.canRead — so a valid
        // signature proves mint-time authorization (closes the cross-user IDOR) and
        // binds expiresAt (so the TTL cannot be forged/extended).
        if (!(storage instanceof LocalStorageAdapter local)) {
            throw new BusinessException(ErrorCode.ASSET_BACKEND_MISMATCH_400);
        }
        // The {bucket} is consumed by the path variable; everything after it
        // is the objectKey. Use the raw request URI so deep keys survive.
        String uri = request.getRequestURI();
        String prefix = "/api/v1/assets/local-stream/" + bucket + "/";
        int idx = uri.indexOf(prefix);
        if (idx < 0) {
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        String objectKey = URLDecoder.decode(uri.substring(idx + prefix.length()), StandardCharsets.UTF_8);
        // Fail closed (404, no existence disclosure) on a missing/forged/tampered signature
        // — including any attempt to extend expiresAt, which is part of the signed payload.
        if (!local.verifyDownloadSignature(bucket, objectKey, expiresAt, sig)) {
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        long now = System.currentTimeMillis() / 1000L;
        if (now > expiresAt) {
            throw new BusinessException(ErrorCode.SIGNED_URL_EXPIRED_403);
        }
        Path target = local.resolveSafe(bucket, objectKey);
        if (!target.toFile().isFile()) {
            throw new BusinessException(ErrorCode.ASSET_NOT_FOUND_404);
        }
        return new FileSystemResource(target);
    }

    /**
     * Pulls a meaningful remaining-seconds TTL out of a signed download URL. The
     * three adapters each encode expiry with a different query parameter:
     * <ul>
     *   <li>Local — {@code expiresAt=<epochSec>} (absolute instant)</li>
     *   <li>Aliyun OSS — {@code Expires=<epochSec>} (absolute instant)</li>
     *   <li>S3 — {@code X-Amz-Expires=<seconds>} (a validity duration, not an instant)</li>
     * </ul>
     * Absolute params return {@code expiry - now}; the S3 duration is returned as-is
     * (it already is the seconds-of-validity minted into the URL). Returns -1 when no
     * recognized parameter is present.
     */
    private static long extractTtl(String signedUrl) {
        int queryStart = signedUrl.indexOf('?');
        if (queryStart < 0 || queryStart == signedUrl.length() - 1) return -1L;
        long now = System.currentTimeMillis() / 1000L;
        for (String part : signedUrl.substring(queryStart + 1).split("&")) {
            try {
                if (part.startsWith("expiresAt=")) {
                    return Math.max(0L, Long.parseLong(part.substring("expiresAt=".length())) - now);
                }
                if (part.startsWith("Expires=")) {
                    return Math.max(0L, Long.parseLong(part.substring("Expires=".length())) - now);
                }
                if (part.startsWith("X-Amz-Expires=")) {
                    return Math.max(0L, Long.parseLong(part.substring("X-Amz-Expires=".length())));
                }
            } catch (NumberFormatException e) {
                return -1L;
            }
        }
        return -1L;
    }
}
