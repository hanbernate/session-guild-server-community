package io.github.hanbernate.guild.api.model;

/**
 * The only three status values the existing plugin understands.
 *
 * <p>The Guild Server's internal ledger has more states; they are mapped before this
 * value reaches the wire. Batch-status error items use the literal
 * {@code missing}, which deliberately is not a member here.</p>
 */
public enum CommissionStatus {
    IN_PROGRESS("in_progress"),
    COMPLETED("completed"),
    DECLINED("declined");

    private final String wireValue;

    CommissionStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static boolean isValid(String value) {
        return fromWireOrNull(value) != null;
    }

    public static CommissionStatus fromWire(String value) {
        CommissionStatus status = fromWireOrNull(value);
        if (status == null) {
            throw new IllegalArgumentException("status must be in_progress, completed or declined: " + value);
        }
        return status;
    }

    public static CommissionStatus fromWireOrNull(String value) {
        for (CommissionStatus status : values()) {
            if (status.wireValue.equals(value)) {
                return status;
            }
        }
        return null;
    }
}
