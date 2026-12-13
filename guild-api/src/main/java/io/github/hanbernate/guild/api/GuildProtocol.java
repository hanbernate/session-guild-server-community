package io.github.hanbernate.guild.api;

/**
 * Constants shared by every implementation of the guild wire protocol.
 *
 * <p>The version is deliberately a single integer. A breaking change moves to
 * a new path prefix and a new set of records; v1 is never re-typed in place.</p>
 */
public final class GuildProtocol {

    /** Wire contract version, carried in every JSON body. */
    public static final int VERSION = 1;

    /** Default route prefix used by the plugin and by both server editions. */
    public static final String CONTROL_PATH = "/guild-remote/v1";

    public static final String IDENTITY_PATH = CONTROL_PATH + "/identity";
    public static final String HEALTH_PATH = CONTROL_PATH + "/health";
    public static final String WORKSPACES_PATH = CONTROL_PATH + "/workspaces";
    public static final String QUESTS_PATH = CONTROL_PATH + "/quests";
    public static final String QUEST_STATUS_BATCH_PATH = QUESTS_PATH + "/status";
    public static final String EVENTS_PATH = CONTROL_PATH + "/events";
    public static final String BLOBS_PATH = CONTROL_PATH + "/blobs";

    public static final int MAX_BATCH_STATUS = 200;

    public static final long DEFAULT_MAX_BODY_BYTES = 2L * 1024 * 1024;
    public static final long DEFAULT_MAX_QUEST_BYTES = 1024 * 1024;
    public static final long DEFAULT_MAX_FILE_BYTES = 64L * 1024 * 1024;
    public static final int DEFAULT_MAX_FILES_PER_SET = 100;
    public static final long DEFAULT_MAX_FILE_SET_BYTES = 256L * 1024 * 1024;
    public static final long DEFAULT_TIMESTAMP_SKEW_SECONDS = 300;
    public static final long DEFAULT_NONCE_TTL_SECONDS = 600;
    public static final int DEFAULT_EVENT_HEARTBEAT_SECONDS = 15;

    public static final String AUTH_ED25519 = "ed25519";
    public static final String AUTH_STATIC = "static";

    private GuildProtocol() {
    }

    /** Path of one quest, with the id validated as a safe path segment. */
    public static String questPath(String questId) {
        return QUESTS_PATH + "/" + GuildIds.requireQuestId(questId);
    }

    public static String appendPath(String questId) {
        return questPath(questId) + "/append";
    }

    public static String resumePath(String questId) {
        return questPath(questId) + "/resume";
    }

    public static String cancelPath(String questId) {
        return questPath(questId) + "/cancel";
    }

    /** Path of one content-addressed blob. */
    public static String blobPath(String digest) {
        return BLOBS_PATH + "/" + GuildIds.requireDigest(digest);
    }
}
