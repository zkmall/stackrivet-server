package com.stackrivet.security.auth.dto;

import java.util.List;

/**
 * Login response body.
 *
 * @param accessToken  HS256 JWT (place in Authorization: Bearer ... header)
 * @param tokenType    always "Bearer"
 * @param expiresIn    seconds until {@code accessToken} expires
 * @param user         lightweight user descriptor
 * @param permissions  flat list of permission tokens (e.g. system:user:list)
 * @param menus        dynamic menu tree, roots only at the top level
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long   expiresIn,
        UserInfo user,
        List<String> permissions,
        List<MenuNode> menus
) {}
