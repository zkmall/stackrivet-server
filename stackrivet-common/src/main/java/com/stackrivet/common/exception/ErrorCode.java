package com.stackrivet.common.exception;

/**
 * Central, compile-time-checked registry of every business error situation in StackRivet.
 *
 * <p>This is the single source of truth for the {@code code} clients branch on and the
 * {@code error.<NAME>} i18n key the {@code message} field localizes through. It is the
 * {@code common} leaf (no Spring / JDBC / web types) so every module can throw against it
 * without introducing a dependency cycle.
 *
 * <p>Each constant carries:
 * <ul>
 *   <li>{@link #code()} — the <b>stable wire code</b> the client sees, unchanged from the
 *       pre-registry string literals. A single wire code may be shared by several constants
 *       when one code historically carried several distinct messages (e.g.
 *       {@code SYSTEM_PARAM_VALUE_INVALID_400}); {@code code()} is therefore <i>not</i> unique
 *       across the enum, but {@link #name()} (and thus {@link #messageKey()}) is.</li>
 *   <li>{@link #messageKey()} — {@code "error." + name()}, the unique bundle key
 *       resolved per request {@code Accept-Language}.</li>
 *   <li>{@link #defaultMessage()} — the current English text, with {@code {0}}/{@code {1}}
 *       {@link java.text.MessageFormat} placeholders where a runtime value was interpolated,
 *       and apostrophes doubled ({@code ''}) in any arg-bearing template so MessageFormat
 *       renders them literally. Used as the English fallback when a bundle lacks the key.</li>
 * </ul>
 *
 * <p>Wire-code convention: a documented module prefix
 * (or framework prefix) plus, in all but the {@code AUTH_LOCKED} legacy case, a
 * {@code _<HTTP>} suffix that {@code GlobalExceptionHandler#inferStatus} maps to a status.
 * {@code ErrorCodeRegistryTest} enforces this and bundle completeness at build time.
 */
public enum ErrorCode {

    // ===== Framework codes (emitted by GlobalExceptionHandler, not by services) =====
    AUTH_401("AUTH_401", "Authentication required"),
    PERM_403("PERM_403", "You do not have permission to perform this action"),
    VALIDATION_400("VALIDATION_400", "Request validation failed"),
    SYSTEM_500("SYSTEM_500", "Internal server error"),
    NOT_FOUND_404("NOT_FOUND_404", "Resource not found"),
    CONFLICT_409("CONFLICT_409",
            "The request conflicts with the current state of a resource (duplicate or constraint violation)"),
    METHOD_NOT_ALLOWED_405("METHOD_NOT_ALLOWED_405", "HTTP method not supported for this endpoint"),

    // ===== code generator =====
    // Shared by every `single-crud`-scaffolded entity's getById/delete not-found path. Generated
    // entities are not known to this closed enum at build time, so they cannot carry a per-entity
    // wire code (e.g. ORDER_NOT_FOUND_404) without breaking compilation; they pass the entity name
    // as {0} and the id as {1} into this one registered, localized situation instead.
    GENERATED_ENTITY_NOT_FOUND_404("GENERATED_ENTITY_NOT_FOUND_404", "{0} not found: {1}"),

    // ===== system · role =====
    SYSTEM_ROLE_NOT_FOUND_404("SYSTEM_ROLE_NOT_FOUND_404", "Role not found: {0}"),
    SYSTEM_ROLE_DUPLICATED_409("SYSTEM_ROLE_DUPLICATED_409", "Role code already exists: {0}"),
    SYSTEM_ROLE_HAS_USERS_409("SYSTEM_ROLE_HAS_USERS_409",
            "Role still has {0} assigned user(s); reassign them first."),

    // ===== system · post =====
    SYSTEM_POST_NOT_FOUND_404("SYSTEM_POST_NOT_FOUND_404", "Post not found: {0}"),
    SYSTEM_POST_DUPLICATED_409("SYSTEM_POST_DUPLICATED_409", "Post code already exists: {0}"),

    // ===== system · user =====
    SYSTEM_USER_NOT_FOUND_404("SYSTEM_USER_NOT_FOUND_404", "User not found: {0}"),
    SYSTEM_USER_DUPLICATED_409("SYSTEM_USER_DUPLICATED_409", "Username already exists: {0}"),
    SYSTEM_USER_PROTECTED_409("SYSTEM_USER_PROTECTED_409", "Cannot delete the bootstrap super admin"),

    // ===== system · param (SYSTEM_PARAM_VALUE_INVALID_400 carries 5 distinct messages) =====
    SYSTEM_PARAM_NOT_FOUND_404("SYSTEM_PARAM_NOT_FOUND_404", "Parameter not found: {0}"),
    SYSTEM_PARAM_DUPLICATED_409("SYSTEM_PARAM_DUPLICATED_409", "Parameter key already exists: {0}"),
    SYSTEM_PARAM_VALUE_NULL_400("SYSTEM_PARAM_VALUE_INVALID_400", "value must not be null"),
    SYSTEM_PARAM_VALUE_NOT_NUMBER_400("SYSTEM_PARAM_VALUE_INVALID_400",
            "value must parse as a number for valueType=number: {0}"),
    SYSTEM_PARAM_VALUE_NOT_BOOLEAN_400("SYSTEM_PARAM_VALUE_INVALID_400",
            "value must be ''true'' or ''false'' for valueType=boolean: {0}"),
    SYSTEM_PARAM_VALUE_NOT_JSON_400("SYSTEM_PARAM_VALUE_INVALID_400",
            "value must be valid JSON for valueType=json"),
    SYSTEM_PARAM_VALUE_UNKNOWN_TYPE_400("SYSTEM_PARAM_VALUE_INVALID_400", "unknown valueType: {0}"),

    // ===== system · menu (SYSTEM_MENU_PARENT_CYCLE_400 carries 2 distinct messages) =====
    SYSTEM_MENU_NOT_FOUND_404("SYSTEM_MENU_NOT_FOUND_404", "Menu not found: {0}"),
    SYSTEM_MENU_PARENT_SELF_400("SYSTEM_MENU_PARENT_CYCLE_400", "A menu cannot be its own parent: {0}"),
    SYSTEM_MENU_PARENT_CYCLE_400("SYSTEM_MENU_PARENT_CYCLE_400", "Moving {0} under {1} would create a cycle"),
    SYSTEM_MENU_HAS_CHILDREN_409("SYSTEM_MENU_HAS_CHILDREN_409",
            "Cannot delete a menu that still has {0} child(ren)"),
    SYSTEM_MENU_HAS_GRANTS_409("SYSTEM_MENU_HAS_GRANTS_409",
            "Cannot delete a menu still granted to {0} role(s)"),
    SYSTEM_MENU_PARENT_NOT_FOUND_404("SYSTEM_MENU_PARENT_NOT_FOUND_404", "Parent menu not found: {0}"),
    SYSTEM_MENU_PERMISSION_DUPLICATED_409("SYSTEM_MENU_PERMISSION_DUPLICATED_409",
            "Permission code already exists: {0}"),

    // ===== system · dept (SYSTEM_DEPT_PARENT_CYCLE_400 carries 2 distinct messages) =====
    SYSTEM_DEPT_NOT_FOUND_404("SYSTEM_DEPT_NOT_FOUND_404", "Department not found: {0}"),
    SYSTEM_DEPT_PARENT_SELF_400("SYSTEM_DEPT_PARENT_CYCLE_400", "A department cannot be its own parent: {0}"),
    SYSTEM_DEPT_PARENT_CYCLE_400("SYSTEM_DEPT_PARENT_CYCLE_400", "Moving {0} under {1} would create a cycle"),
    SYSTEM_DEPT_HAS_CHILDREN_409("SYSTEM_DEPT_HAS_CHILDREN_409",
            "Cannot delete a department that still has {0} child(ren)"),
    SYSTEM_DEPT_HAS_USERS_409("SYSTEM_DEPT_HAS_USERS_409",
            "Cannot delete a department that still has {0} assigned user(s)"),
    SYSTEM_DEPT_PARENT_NOT_FOUND_404("SYSTEM_DEPT_PARENT_NOT_FOUND_404", "Parent department not found: {0}"),
    SYSTEM_DEPT_DUPLICATED_409("SYSTEM_DEPT_DUPLICATED_409", "Department code already exists: {0}"),

    // ===== system · dict =====
    SYSTEM_DICT_TYPE_NOT_FOUND_404("SYSTEM_DICT_TYPE_NOT_FOUND_404", "Dictionary type not found: {0}"),
    SYSTEM_DICT_TYPE_DUPLICATED_409("SYSTEM_DICT_TYPE_DUPLICATED_409",
            "Dictionary type code already exists: {0}"),
    SYSTEM_DICT_TYPE_HAS_ITEMS_409("SYSTEM_DICT_TYPE_HAS_ITEMS_409",
            "Cannot delete a dictionary type that still has {0} item(s). Delete the items first."),
    SYSTEM_DICT_ITEM_NOT_FOUND_404("SYSTEM_DICT_ITEM_NOT_FOUND_404", "Dictionary item not found: {0}"),
    SYSTEM_DICT_ITEM_DUPLICATED_409("SYSTEM_DICT_ITEM_DUPLICATED_409",
            "Dictionary item value already exists in this type: {0}"),

    // ===== asset =====
    ASSET_BACKEND_MISMATCH_400("ASSET_BACKEND_MISMATCH_400",
            "/local-stream only valid when storage-type=local"),
    ASSET_NOT_FOUND_404("ASSET_NOT_FOUND_404", "Asset not found"),
    SIGNED_URL_EXPIRED_403("SIGNED_URL_EXPIRED_403", "Signed URL has expired"),
    ASSET_BUCKET_FORBIDDEN_400("ASSET_BUCKET_FORBIDDEN_400",
            "Bucket ''{0}'' is not in stackrivet.asset.allowed-buckets (or the default-bucket)"),
    ASSET_STORAGE_WRITE_500("ASSET_STORAGE_WRITE_500", "Failed to write to storage backend"),
    ASSET_EMPTY_400("ASSET_EMPTY_400", "Upload requires a non-empty file part"),
    ASSET_TOO_LARGE_413("ASSET_TOO_LARGE_413", "File size {0} exceeds max {1}"),
    ASSET_MIME_FORBIDDEN_400("ASSET_MIME_FORBIDDEN_400", "MIME type ''{0}'' is not in the allow-list"),
    ASSET_EXTENSION_FORBIDDEN_400("ASSET_EXTENSION_FORBIDDEN_400", "Extension ''{0}'' is not in the allow-list"),
    // presigned / multipart upload (large-file path)
    ASSET_PRESIGN_UNSUPPORTED_400("ASSET_PRESIGN_UNSUPPORTED_400",
            "Presigned upload is not supported by the local storage backend; use POST /api/v1/assets/upload"),
    ASSET_UPLOAD_NOT_PENDING_409("ASSET_UPLOAD_NOT_PENDING_409", "Asset is not awaiting upload completion: {0}"),
    ASSET_OBJECT_MISSING_409("ASSET_OBJECT_MISSING_409", "No uploaded object found for this asset; upload before completing"),
    ASSET_SIZE_MISMATCH_400("ASSET_SIZE_MISMATCH_400", "Uploaded size {0} does not match the declared size {1}"),

    // ===== generator (GENERATOR_METADATA_READ_FAILED_500 + GENERATOR_TABLE_NOT_FOUND_404 each carry 2) =====
    GENERATOR_TEMPLATE_RENDER_FAILED_500("GENERATOR_TEMPLATE_RENDER_FAILED_500",
            "Failed to render template {0}: {1}"),
    GENERATOR_METADATA_READ_FAILED_500("GENERATOR_METADATA_READ_FAILED_500",
            "Failed to read database metadata: {0}"),
    GENERATOR_TABLE_METADATA_READ_FAILED_500("GENERATOR_METADATA_READ_FAILED_500",
            "Failed to read table metadata: {0}"),
    GENERATOR_TABLE_DUPLICATED_409("GENERATOR_TABLE_DUPLICATED_409",
            "Table already imported (pass overwrite=true to replace): {0}"),
    GENERATOR_TABLE_NOT_FOUND_404("GENERATOR_TABLE_NOT_FOUND_404", "Generator table not found: {0}"),
    GENERATOR_PHYSICAL_TABLE_NOT_FOUND_404("GENERATOR_TABLE_NOT_FOUND_404",
            "Physical table not found or has no columns: {0}"),
    GENERATOR_OUTPUT_READ_FAILED_500("GENERATOR_OUTPUT_READ_FAILED_500",
            "Failed to read generated file {0}: {1}"),
    GENERATOR_OUTPUT_WRITE_FAILED_500("GENERATOR_OUTPUT_WRITE_FAILED_500",
            "Failed to write generated file {0}: {1}"),
    GENERATOR_OUTPUT_PATH_INVALID_400("GENERATOR_OUTPUT_PATH_INVALID_400",
            "Refusing to write outside the output root: {0}"),

    // ===== task (TASK_STATUS_INVALID_400 carries 2 distinct messages) =====
    TASK_INSTANCE_NOT_FOUND_404("TASK_INSTANCE_NOT_FOUND_404", "Task instance not found: {0}"),
    TASK_RETRY_LIMIT_409("TASK_RETRY_LIMIT_409", "Task retry limit reached for {0}: {1}/{2}"),
    TASK_PROGRESS_INVALID_400("TASK_PROGRESS_INVALID_400", "Task progress must be between 0 and 100"),
    TASK_STATUS_TRANSITION_409("TASK_STATUS_TRANSITION_409", "Cannot transition task {0} from {1} to {2}"),
    TASK_STATUS_BLANK_400("TASK_STATUS_INVALID_400", "Task status must not be blank"),
    TASK_STATUS_INVALID_400("TASK_STATUS_INVALID_400", "Unknown task status: {0}"),

    // ===== demo =====
    TICKET_NOT_FOUND_404("TICKET_NOT_FOUND_404", "Ticket not found: {0}"),

    // ===== security =====
    AUTH_LOCKED("AUTH_LOCKED",
            "Account temporarily locked after too many failed login attempts. Try again later.");

    private final String code;
    private final String defaultMessage;

    ErrorCode(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    /** The stable wire code clients branch on (never localized; may be shared across constants). */
    public String code() {
        return code;
    }

    /** The unique i18n bundle key: {@code "error." + name()}. */
    public String messageKey() {
        return "error." + name();
    }

    /**
     * The English template (the pre-registry text), with {@code {n}} placeholders and doubled
     * apostrophes for arg-bearing messages. Used as the English fallback and the canonical
     * value of the {@code error.<NAME>} key in {@code messages.properties}.
     */
    public String defaultMessage() {
        return defaultMessage;
    }
}
