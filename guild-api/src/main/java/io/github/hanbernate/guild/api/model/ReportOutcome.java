package io.github.hanbernate.guild.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/**
 * Outcome of one report event in a round.
 */
public enum ReportOutcome {
    ASK("ask"),
    ACCEPTED("accepted"),
    DECLINED("declined"),
    COMPLETED("completed");

    private final String wireValue;

    ReportOutcome(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    @JsonCreator
    public static ReportOutcome fromWire(String value) {
        ReportOutcome outcome = fromWireOrNull(value);
        if (outcome == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "outcome must be ask, accepted, declined or completed: " + value);
        }
        return outcome;
    }

    public static ReportOutcome fromWireOrNull(String value) {
        for (ReportOutcome outcome : values()) {
            if (outcome.wireValue.equals(value)) {
                return outcome;
            }
        }
        return null;
    }
}
