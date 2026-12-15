package io.github.hanbernate.guild.api.model;

/**
 * Outcome of one reported round.
 */
public enum CommissionOutcome {
    COMPLETED("completed"),
    DECLINED("declined");

    private final String wireValue;

    CommissionOutcome(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static boolean isValid(String value) {
        return fromWireOrNull(value) != null;
    }

    public static CommissionOutcome fromWire(String value) {
        CommissionOutcome outcome = fromWireOrNull(value);
        if (outcome == null) {
            throw new IllegalArgumentException("outcome must be completed or declined: " + value);
        }
        return outcome;
    }

    public static CommissionOutcome fromWireOrNull(String value) {
        for (CommissionOutcome outcome : values()) {
            if (outcome.wireValue.equals(value)) {
                return outcome;
            }
        }
        return null;
    }
}
