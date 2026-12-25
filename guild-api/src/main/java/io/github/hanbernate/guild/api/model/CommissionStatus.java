package io.github.hanbernate.guild.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/**
 * Commission status.
 *
 * <p>The Guild Server's internal ledger has more states; they are mapped before this
 * value reaches the wire. {@code MISSING} is used only for an unreadable item in a
 * batch query; it is not a business state.</p>
 */
public enum CommissionStatus {
    IN_PROGRESS("in_progress"),
    COMPLETED("completed"),
    DECLINED("declined"),
    MISSING("missing");

    private final String wireValue;

    CommissionStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    public static boolean isValid(String value) {
        return fromWireOrNull(value) != null;
    }

    @JsonCreator
    public static CommissionStatus fromWire(String value) {
        CommissionStatus status = fromWireOrNull(value);
        if (status == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "status must be in_progress, completed, declined or missing: " + value);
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
