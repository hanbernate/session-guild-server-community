package io.github.hanbernate.guild.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** Whether the current round has been accepted by the receiving node. */
public enum Acceptance {
    PENDING("pending"),
    ACCEPTED("accepted");

    private final String wireValue;

    Acceptance(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    @JsonCreator
    public static Acceptance fromWire(String value) {
        Acceptance acceptance = fromWireOrNull(value);
        if (acceptance == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "acceptance must be pending or accepted: " + value);
        }
        return acceptance;
    }

    public static Acceptance fromWireOrNull(String value) {
        for (Acceptance acceptance : values()) {
            if (acceptance.wireValue.equals(value)) {
                return acceptance;
            }
        }
        return null;
    }
}
