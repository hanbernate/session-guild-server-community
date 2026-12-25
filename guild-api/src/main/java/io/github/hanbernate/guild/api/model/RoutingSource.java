package io.github.hanbernate.guild.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** How a remote target was selected. */
public enum RoutingSource {
    USER_SELECTED("user_selected"),
    MODEL_INFERRED("model_inferred");

    private final String wireValue;

    RoutingSource(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    @JsonCreator
    public static RoutingSource fromWire(String value) {
        RoutingSource source = fromWireOrNull(value);
        if (source == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "routing source must be user_selected or model_inferred: " + value);
        }
        return source;
    }

    public static RoutingSource fromWireOrNull(String value) {
        for (RoutingSource source : values()) {
            if (source.wireValue.equals(value)) {
                return source;
            }
        }
        return null;
    }
}
