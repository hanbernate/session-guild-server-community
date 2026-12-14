package io.github.hanbernate.guild.api.error;

import java.util.Optional;

/**
 * Stable machine-readable error codes and the HTTP status each one normally
 * travels with.
 *
 * <p>The existing plugin classifies failures by HTTP status. New clients can
 * branch on the code. Unknown future codes must be treated as
 * {@link #REQUEST} by a client that does not know them.</p>
 */
public enum GuildErrorCode {
    UNREACHABLE("unreachable", 502, false),
    TIMEOUT("timeout", 504, false),
    UNAUTHORIZED("unauthorized", 401, true),
    FORBIDDEN("forbidden", 403, true),
    NOT_FOUND("not-found", 404, true),
    CONFLICT("conflict", 409, true),
    REQUEST("request", 400, false),
    SERVER("server", 500, false),
    PROTOCOL("protocol", 400, true),
    NOT_CONFIGURED("not-configured", 400, true),
    FILES_DISABLED("files-disabled", 403, true),
    FILES_UNSUPPORTED("files-unsupported", 503, false),
    BLOB_MISSING("blob-missing", 409, true),
    BLOB_EXPIRED("blob-expired", 410, true),
    NODE_OFFLINE("node-offline", 503, false),
    WORKSPACE_NOT_FOUND("workspace-not-found", 400, true),
    QUOTA_EXCEEDED("quota-exceeded", 413, false),
    RATE_LIMITED("rate-limited", 429, false);

    private final String wireCode;
    private final int httpStatus;
    private final boolean terminal;

    GuildErrorCode(String wireCode, int httpStatus, boolean terminal) {
        this.wireCode = wireCode;
        this.httpStatus = httpStatus;
        this.terminal = terminal;
    }

    public String wireCode() {
        return wireCode;
    }

    public int httpStatus() {
        return httpStatus;
    }

    /** Whether retrying the same operation without a configuration change cannot help. */
    public boolean terminal() {
        return terminal;
    }

    public static Optional<GuildErrorCode> fromWire(String code) {
        for (GuildErrorCode candidate : values()) {
            if (candidate.wireCode.equals(code)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
