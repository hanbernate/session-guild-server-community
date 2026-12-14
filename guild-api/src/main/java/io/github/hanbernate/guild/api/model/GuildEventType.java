package io.github.hanbernate.guild.api.model;

/**
 * SSE event names used by {@code GET /events}.
 */
public enum GuildEventType {
    /** First frame on a subscription. */
    READY("ready"),
    /** Hub to receiving node: a quest was published to it. */
    QUEST_ASSIGNED("quest.assigned"),
    /** Hub to receiving node: follow-up delivered or next round opened. */
    QUEST_APPENDED("quest.appended"),
    /** Hub to receiving node: wake or restore the contractor session. */
    QUEST_RESUMED("quest.resumed"),
    /** Hub to receiving node: one attachment is available. */
    BLOB_UPLOADED("blob.uploaded"),
    /** Hub to initiating node: one round was reported. */
    QUEST_REPORTED("quest.reported");

    private final String wireValue;

    GuildEventType(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static GuildEventType fromWire(String value) {
        for (GuildEventType type : values()) {
            if (type.wireValue.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown guild event type: " + value);
    }
}
