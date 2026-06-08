package com.stackrivet.system.user.dto;

import com.stackrivet.common.status.ValidStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param roleIds Triadic-semantics role grants:
 *                <ul>
 *                  <li>{@code null} / omitted ⇒ leave existing
 *                      {@code sr_sys_user_role} rows untouched</li>
 *                  <li>{@code []} (non-null but empty) ⇒ clear all grants for this user</li>
 *                  <li>non-empty list ⇒ atomic replace
 *                      ({@code DELETE} then re-{@code INSERT}) inside the same
 *                      {@code @Transactional} boundary that mutates the user row</li>
 *                </ul>
 */
public record UserUpdateRequest(
        @Size(min = 1, max = 64) String nickname,
        @Email @Size(max = 128)  String email,
        @Size(max = 32)          String mobile,
        @Size(max = 32)          String deptId,
        @ValidStatus
        String status,
        // Bounds the IN-lookup + per-row replace in requireRolesInTenant; 200 is far above any
        // real roles-per-user count, so it never blocks a legit grant, only an amplification.
        @Size(max = 200) List<String> roleIds
) {}
