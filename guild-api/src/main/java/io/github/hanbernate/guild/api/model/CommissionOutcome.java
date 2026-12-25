package io.github.hanbernate.guild.api.model;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/**
 * Legacy terminal outcome enum kept for internal re-exports.
 */
public enum CommissionOutcome {
    ASK("ask"),
    ACCEPTED("accepted"),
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
            throw new GuildException(GuildErrorCode.REQUEST,
                    "outcome must be ask, accepted, completed or declined: " + value);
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
