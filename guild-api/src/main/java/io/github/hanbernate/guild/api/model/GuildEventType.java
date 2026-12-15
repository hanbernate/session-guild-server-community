package io.github.hanbernate.guild.api.model;

/**
 * SSE event names used by {@code GET /events}.
 */
public enum GuildEventType {
    /** First frame on a subscription. */
    READY("ready"),
    /** Guild Server to receiving node: a commission was published to it. */
    COMMISSION_ASSIGNED("commission.assigned"),
    /** Guild Server to receiving node: follow-up delivered or next round opened. */
    COMMISSION_APPENDED("commission.appended"),
    /** Guild Server to receiving node: wake or restore the agent session. */
    COMMISSION_RESUMED("commission.resumed"),
    /** Guild Server to receiving node: one attachment is available. */
    BLOB_UPLOADED("blob.uploaded"),
    /** Guild Server to initiating node: one round was reported. */
    COMMISSION_REPORTED("commission.reported");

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
