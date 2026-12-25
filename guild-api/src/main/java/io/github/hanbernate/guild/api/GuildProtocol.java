package io.github.hanbernate.guild.api;

/**
 * Constants shared by every implementation of the guild wire protocol.
 *
 * <p>The version is deliberately a single integer, carried by the path prefix
 * ({@code /guild-remote/v1}) rather than by a JSON field. A breaking change
 * moves to a new path prefix and a new set of records; v1 is never re-typed in place.</p>
 */
public final class GuildProtocol {

    /** Wire contract version, expressed by the {@link #CONTROL_PATH} prefix. */
    public static final int VERSION = 1;

    /** Default route prefix used by the plugin and by both server editions. */
    public static final String CONTROL_PATH = "/guild-remote/v1";

    public static final String WORKSPACES_PATH = CONTROL_PATH + "/workspaces";
    public static final String COMMISSIONS_PATH = CONTROL_PATH + "/commissions";
    public static final String COMMISSION_STATUS_BATCH_PATH = COMMISSIONS_PATH + "/status";
    public static final String EVENTS_PATH = CONTROL_PATH + "/events";
    public static final String BLOBS_PATH = CONTROL_PATH + "/blobs";

    public static final int MAX_BATCH_STATUS = 200;

    public static final long DEFAULT_MAX_BODY_BYTES = 2L * 1024 * 1024;
    public static final long DEFAULT_MAX_COMMISSION_BYTES = 1024 * 1024;
    public static final long DEFAULT_MAX_FILE_BYTES = 64L * 1024 * 1024;
    public static final int DEFAULT_MAX_FILES_PER_SET = 100;
    public static final long DEFAULT_MAX_FILE_SET_BYTES = 256L * 1024 * 1024;
    public static final long DEFAULT_TIMESTAMP_SKEW_SECONDS = 300;
    public static final long DEFAULT_NONCE_TTL_SECONDS = 600;
    public static final int DEFAULT_EVENT_HEARTBEAT_SECONDS = 15;

    public static final String AUTH_ED25519 = "ed25519";
    public static final String AUTH_RSA = "rsa";
    public static final String AUTH_STATIC = "static";

    private GuildProtocol() {
    }

    /** Path of one commission, with the id validated as a safe path segment. */
    public static String commissionPath(String commissionId) {
        return COMMISSIONS_PATH + "/" + ValidationUtils.requireCommissionId(commissionId);
    }

    public static String appendPath(String commissionId) {
        return commissionPath(commissionId) + "/append";
    }

    public static String resumePath(String commissionId) {
        return commissionPath(commissionId) + "/resume";
    }

    /** Download one attachment the commission references. */
    public static String commissionBlobPath(String commissionId, String digest) {
        return commissionPath(commissionId) + "/blobs/" + ValidationUtils.requireDigest(digest);
    }
}
