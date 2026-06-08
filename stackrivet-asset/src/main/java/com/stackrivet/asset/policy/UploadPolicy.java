package com.stackrivet.asset.policy;

import com.stackrivet.asset.config.AssetProperties;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;

/**
 * Enforces the upload contract before any bytes are persisted:
 * extension whitelist, MIME-type whitelist, size limit, non-empty.
 *
 * <p>Error codes follow the {@code ASSET_*} prefix:
 * <ul>
 *   <li>{@code ASSET_EMPTY_400} — zero-byte file or missing file part</li>
 *   <li>{@code ASSET_EXTENSION_FORBIDDEN_400} — extension not in {@code allowedExtensions}</li>
 *   <li>{@code ASSET_MIME_FORBIDDEN_400} — Content-Type not in {@code allowedMimeTypes}</li>
 *   <li>{@code ASSET_TOO_LARGE_413} — file size exceeds {@code max-file-size}</li>
 * </ul>
 *
 * <p>An empty whitelist (Set.of()) is interpreted as "accept anything" so OPS
 * can opt-out per policy without changing code; the defaults in {@link AssetProperties}
 * are a dev-conservative whitelist of common image/document MIME types and extensions.
 */
@Component
public class UploadPolicy {

    private final AssetProperties properties;

    public UploadPolicy(AssetProperties properties) {
        this.properties = properties;
    }

    /**
     * Throws {@link BusinessException} on the first policy violation; returns the
     * resolved extension (lowercase, no dot, or {@code null}) when accepted so
     * the caller doesn't have to parse the filename twice.
     */
    public String accept(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.ASSET_EMPTY_400);
        }
        return validate(file.getOriginalFilename(), file.getContentType(), file.getSize());
    }

    /**
     * Validate <em>declared</em> upload metadata — the presigned/multipart path, where no
     * {@code MultipartFile} exists because the bytes go straight to the storage backend. Applies the
     * same contract (non-empty, size limit, MIME + extension whitelists) and returns
     * the resolved extension. Throws {@link BusinessException} on the first violation.
     */
    public String validate(String originalName, String contentType, long sizeBytes) {
        if (sizeBytes <= 0) {
            throw new BusinessException(ErrorCode.ASSET_EMPTY_400);
        }
        if (sizeBytes > properties.getMaxFileSize()) {
            throw new BusinessException(ErrorCode.ASSET_TOO_LARGE_413, sizeBytes, properties.getMaxFileSize());
        }

        if (!properties.getAllowedMimeTypes().isEmpty()
                && (contentType == null || !properties.getAllowedMimeTypes().contains(contentType.toLowerCase(Locale.ROOT)))) {
            throw new BusinessException(ErrorCode.ASSET_MIME_FORBIDDEN_400, contentType);
        }

        String ext = extractExtension(originalName);
        if (!properties.getAllowedExtensions().isEmpty()) {
            if (ext == null || !properties.getAllowedExtensions().contains(ext)) {
                throw new BusinessException(ErrorCode.ASSET_EXTENSION_FORBIDDEN_400, ext);
            }
        }
        return ext;
    }

    static String extractExtension(String originalName) {
        if (originalName == null) return null;
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) return null;
        return originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
