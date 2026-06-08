package com.stackrivet.system.user.dto;

import com.stackrivet.common.status.ValidStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param roleIds Optional initial role grants persisted into
 *                {@code sr_sys_user_role} in the same transaction as the user
 *                row insert. {@code null} or empty list ⇒ no grants on create.
 */
public record UserCreateRequest(
        @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$") String username,
        @NotBlank @Size(min = 6, max = 128) String password,
        @NotBlank @Size(max = 64) String nickname,
        @Email @Size(max = 128) String email,
        @Size(max = 32) String mobile,
        @Size(max = 32) String deptId,
        @ValidStatus
        String status,
        // Bounds the IN-lookup + per-row insert in requireRolesInTenant; 200 is far above any
        // real roles-per-user count, so it never blocks a legit grant, only an amplification.
        @Size(max = 200) List<String> roleIds
) {}
