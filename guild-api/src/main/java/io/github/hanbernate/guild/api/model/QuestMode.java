package io.github.hanbernate.guild.api.model;

/**
 * Reporting discipline of one quest round.
 */
public enum QuestMode {
    REVIEW("review"),
    UNATTENDED("unattended");

    private final String wireValue;

    QuestMode(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static boolean isValid(String value) {
        return REVIEW.wireValue.equals(value) || UNATTENDED.wireValue.equals(value);
    }

    public static QuestMode fromWire(String value) {
        if (REVIEW.wireValue.equals(value)) {
            return REVIEW;
        }
        if (UNATTENDED.wireValue.equals(value)) {
            return UNATTENDED;
        }
        throw new IllegalArgumentException("mode must be \"review\" or \"unattended\": " + value);
    }

    /** {@code null}/blank defaults to {@code review}; unknown values are rejected. */
    public static String normalizeOrDefault(String value) {
        return value == null || value.isBlank() ? REVIEW.wireValue : fromWire(value).wireValue;
    }

    /** {@code null}/blank stays {@code null}; a present value must be valid. */
    public static String validateOptional(String value) {
        return value == null || value.isBlank() ? null : fromWire(value).wireValue;
    }
}
