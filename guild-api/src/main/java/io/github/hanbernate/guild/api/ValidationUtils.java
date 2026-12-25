package io.github.hanbernate.guild.api;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.util.regex.Pattern;

/**
 * Identifier syntax and small normalization helpers.
 *
 * <p>All identifiers are opaque on the wire. The patterns here exist so both
 * editions reject the same malformed values before they reach storage or a
 * remote node. They are intentionally narrower than "any string": node ids
 * become directory names in the plugin's blob store, and commission ids become path
 * segments.</p>
 *
 * <p>This is the shared wire-format vocabulary, not the request validator.
 * The pattern constants feed JSR303 annotations on inbound request types and
 * the protocol's own parsers. Inbound request DTOs use JSR303
 * ({@code @NotBlank}, {@code @Pattern}, {@code @Size}, {@code @Valid}) and
 * method-parameter constraints. Response DTOs are results and carry no
 * validation. The {@code require*} helpers are only early invariant guards
 * for internal value-object and security-parser construction, where Bean
 * Validation is not invoked automatically; do not use them for HTTP request
 * or response field validation.</p>
 */
public final class ValidationUtils {

    /** Plugin-compatible commission id, at most 128 characters. */
    public static final String COMMISSION_ID_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$";
    public static final Pattern COMMISSION_ID = Pattern.compile(COMMISSION_ID_PATTERN);

    /** Node id, at most 64 characters. Colon and slash are not allowed. */
    public static final String NODE_ID_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$";
    public static final Pattern NODE_ID = Pattern.compile(NODE_ID_PATTERN);

    /** Workspace id inside one node, at most 128 characters. */
    public static final String WORKSPACE_ID_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$";
    public static final Pattern WORKSPACE_ID = Pattern.compile(WORKSPACE_ID_PATTERN);

    /** Group id, at most 64 characters. */
    public static final String GROUP_ID_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$";
    public static final Pattern GROUP_ID = Pattern.compile(GROUP_ID_PATTERN);

    /** Content digest: {@code sha256:<64 lowercase hex>}. */
    public static final String DIGEST_PATTERN = "^sha256:[a-f0-9]{64}$";
    public static final Pattern DIGEST = Pattern.compile(DIGEST_PATTERN);

    /** Commission ACL: three octal digits for owner, receiving group and other. */
    public static final String ACCESS_MODE_PATTERN = "^[0-7]{3}$";
    public static final Pattern ACCESS_MODE = Pattern.compile(ACCESS_MODE_PATTERN);

    private ValidationUtils() {
    }

    public static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new GuildException(GuildErrorCode.REQUEST, field + " must not be blank");
        }
        return value;
    }

    /** Trim an optional human-entered value; blank becomes {@code null}. */
    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean isValidCommissionId(String value) {
        return value != null && COMMISSION_ID.matcher(value).matches();
    }

    public static String requireCommissionId(String value) {
        if (!isValidCommissionId(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "commissionId must match " + COMMISSION_ID.pattern());
        }
        return value;
    }

    public static boolean isValidNodeId(String value) {
        return value != null && NODE_ID.matcher(value).matches();
    }

    public static String requireNodeId(String value) {
        if (!isValidNodeId(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "node id must match " + NODE_ID.pattern());
        }
        return value;
    }

    public static boolean isValidWorkspaceId(String value) {
        return value != null && WORKSPACE_ID.matcher(value).matches();
    }

    public static String requireWorkspaceId(String value) {
        if (!isValidWorkspaceId(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "workspace id must match " + WORKSPACE_ID.pattern());
        }
        return value;
    }

    public static boolean isValidGroupId(String value) {
        return value != null && GROUP_ID.matcher(value).matches();
    }

    public static String requireGroupId(String value) {
        if (!isValidGroupId(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "group id must match " + GROUP_ID.pattern());
        }
        return value;
    }

    public static boolean isValidDigest(String value) {
        return value != null && DIGEST.matcher(value).matches();
    }

    public static String requireDigest(String value) {
        if (!isValidDigest(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "digest must match " + DIGEST.pattern());
        }
        return value;
    }

    public static boolean isValidAccessMode(String value) {
        return value != null && ACCESS_MODE.matcher(value).matches();
    }

    public static String requireAccessMode(String value) {
        if (!isValidAccessMode(value)) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "access mode must match " + ACCESS_MODE.pattern());
        }
        return value;
    }

}
