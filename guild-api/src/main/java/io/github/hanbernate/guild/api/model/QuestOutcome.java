package io.github.hanbernate.guild.api.model;

/**
 * Outcome of one reported round.
 */
public enum QuestOutcome {
    COMPLETED("completed"),
    DECLINED("declined");

    private final String wireValue;

    QuestOutcome(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static boolean isValid(String value) {
        return fromWireOrNull(value) != null;
    }

    public static QuestOutcome fromWire(String value) {
        QuestOutcome outcome = fromWireOrNull(value);
        if (outcome == null) {
            throw new IllegalArgumentException("outcome must be completed or declined: " + value);
        }
        return outcome;
    }

    public static QuestOutcome fromWireOrNull(String value) {
        for (QuestOutcome outcome : values()) {
            if (outcome.wireValue.equals(value)) {
                return outcome;
            }
        }
        return null;
    }
}
