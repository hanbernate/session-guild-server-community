package io.github.hanbernate.guild.api.model;

/**
 * SSE event names used by {@code GET /events}.
 */
public enum GuildEventType {
    READY("ready"),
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
