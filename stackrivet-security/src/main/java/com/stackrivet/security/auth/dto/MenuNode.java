package com.stackrivet.security.auth.dto;

import java.util.List;

/**
 * Menu tree node returned by the login + /me responses.
 * The frontend builds dynamic routes from this list.
 */
public record MenuNode(
        String id,
        String parentId,
        String type,
        String title,
        String path,
        String component,
        String permission,
        String icon,
        int    sortOrder,
        boolean visible,
        List<MenuNode> children
) {}
