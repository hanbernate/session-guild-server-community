package io.github.hanbernate.guild.api;

import io.github.hanbernate.guild.api.model.WorkspaceKey;

import java.util.regex.Pattern;

/**
 * Identifier syntax and small normalization helpers.
 *
 * <p>All identifiers are opaque on the wire. The patterns here exist so both
 * editions reject the same malformed values before they reach storage or a
 * remote node. They are intentionally narrower than "any string": node ids
 * become directory names in the plugin's blob store, and commission ids become path
 * segments.</p>
 */
public final class GuildIds {

    /** Plugin-compatible commission id, at most 128 characters. */
    public static final Pattern COMMISSION_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$");

    /** Node id, at most 64 characters. Colon and slash are not allowed. */
    public static final Pattern NODE_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$");

    /** Workspace id inside one node, at most 128 characters. */
    public static final Pattern WORKSPACE_REMOTE_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$");

    /** Group id, at most 64 characters. */
    public static final Pattern GROUP_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$");

    /** Content digest: {@code sha256:<64 lowercase hex>}. */
    public static final Pattern DIGEST = Pattern.compile("^sha256:[a-f0-9]{64}$");

    private GuildIds() {
    }

    public static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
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
            throw new IllegalArgumentException("commissionId must match " + COMMISSION_ID.pattern());
        }
        return value;
    }

    public static boolean isValidNodeId(String value) {
        return value != null && NODE_ID.matcher(value).matches();
    }

    public static String requireNodeId(String value) {
        if (!isValidNodeId(value)) {
            throw new IllegalArgumentException("node id must match " + NODE_ID.pattern());
        }
        return value;
    }

    public static boolean isValidWorkspaceRemoteId(String value) {
        return value != null && WORKSPACE_REMOTE_ID.matcher(value).matches();
    }

    public static String requireWorkspaceRemoteId(String value) {
        if (!isValidWorkspaceRemoteId(value)) {
            throw new IllegalArgumentException("workspace remote id must match " + WORKSPACE_REMOTE_ID.pattern());
        }
        return value;
    }

    public static boolean isValidGroupId(String value) {
        return value != null && GROUP_ID.matcher(value).matches();
    }

    public static String requireGroupId(String value) {
        if (!isValidGroupId(value)) {
            throw new IllegalArgumentException("group id must match " + GROUP_ID.pattern());
        }
        return value;
    }

    public static boolean isValidDigest(String value) {
        return value != null && DIGEST.matcher(value).matches();
    }

    public static String requireDigest(String value) {
        if (!isValidDigest(value)) {
            throw new IllegalArgumentException("digest must match " + DIGEST.pattern());
        }
        return value;
    }

    /** Build the routing key {@code nodeId/remoteId}. */
    public static String workspaceId(String nodeId, String remoteId) {
        return requireNodeId(nodeId) + "/" + requireWorkspaceRemoteId(remoteId);
    }

    /** Split and validate a routing key returned by {@code GET /workspaces}. */
    public static WorkspaceKey parseWorkspaceId(String value) {
        requireNonBlank(value, "workspace id");
        int slash = value.indexOf('/');
        if (slash <= 0 || slash == value.length() - 1 || value.indexOf('/', slash + 1) >= 0) {
            throw new IllegalArgumentException("workspace id must be nodeId/remoteId: " + value);
        }
        return new WorkspaceKey(value.substring(0, slash), value.substring(slash + 1));
    }
}
