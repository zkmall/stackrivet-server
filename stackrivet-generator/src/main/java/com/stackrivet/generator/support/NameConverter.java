package com.stackrivet.generator.support;

/**
 * Pure naming conversions for code generation:
 * snake_case DB names → PascalCase class names, camelCase field names,
 * kebab-case resource paths. Optional table-prefix stripping (e.g. {@code sr_},
 * {@code biz_}) before class-name derivation.
 *
 * <p>No Spring, no DB — total functions covered by a plain unit test.
 */
public final class NameConverter {

    private NameConverter() {}

    /** {@code biz_order} → {@code BizOrder}; with prefix {@code biz_} → {@code Order}. */
    public static String toClassName(String tableName, String stripPrefix) {
        String base = stripPrefix(tableName, stripPrefix);
        return toPascalCase(base);
    }

    public static String toClassName(String tableName) {
        return toClassName(tableName, null);
    }

    /** {@code order_no} → {@code orderNo}. */
    public static String toFieldName(String columnName) {
        String pascal = toPascalCase(columnName);
        if (pascal.isEmpty()) return pascal;
        return Character.toLowerCase(pascal.charAt(0)) + pascal.substring(1);
    }

    /** {@code biz_order} (prefix {@code biz_}) → {@code order}; used in URL paths. */
    public static String toResourceName(String tableName, String stripPrefix) {
        String base = stripPrefix(tableName, stripPrefix);
        return base.toLowerCase().replace('_', '-');
    }

    public static String toResourceName(String tableName) {
        return toResourceName(tableName, null);
    }

    /** {@code Order} → {@code order}; {@code SysUser} → {@code sys-user}. Resource path from class name. */
    public static String classToKebab(String className) {
        if (className == null || className.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(className.length() + 4);
        for (int i = 0; i < className.length(); i++) {
            char c = className.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) sb.append('-');
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Pluralize the final segment of a kebab resource name for the REST collection
     * path (collections are plural nouns). Pragmatic English
     * rules cover the common cases. {@code ticket} → {@code tickets},
     * {@code category} → {@code categories}, {@code box} → {@code boxes},
     * {@code sys-user} → {@code sys-users}.
     */
    public static String pluralize(String kebab) {
        if (kebab == null || kebab.isEmpty()) return kebab;
        int dash = kebab.lastIndexOf('-');
        String head = kebab.substring(0, dash + 1);   // "" when no dash present
        String word = kebab.substring(dash + 1);
        if (word.isEmpty()) return kebab;
        String plural;
        if (word.endsWith("y") && word.length() > 1
                && "aeiou".indexOf(word.charAt(word.length() - 2)) < 0) {
            plural = word.substring(0, word.length() - 1) + "ies";
        } else if (word.endsWith("s") || word.endsWith("x") || word.endsWith("z")
                || word.endsWith("ch") || word.endsWith("sh")) {
            plural = word + "es";
        } else {
            plural = word + "s";
        }
        return head + plural;
    }

    /** {@code BizOrder} → {@code bizOrder}. */
    public static String decapitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private static String stripPrefix(String name, String stripPrefix) {
        if (name == null) return "";
        String n = name.trim();
        if (stripPrefix != null && !stripPrefix.isEmpty()
                && n.toLowerCase().startsWith(stripPrefix.toLowerCase())
                && n.length() > stripPrefix.length()) {
            n = n.substring(stripPrefix.length());
        }
        return n;
    }

    private static String toPascalCase(String snake) {
        if (snake == null || snake.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(snake.length());
        boolean upperNext = true;
        for (char c : snake.toCharArray()) {
            if (c == '_' || c == '-' || c == ' ') {
                upperNext = true;
            } else if (upperNext) {
                sb.append(Character.toUpperCase(c));
                upperNext = false;
            } else {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.toString();
    }
}
