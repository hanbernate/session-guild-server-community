package io.github.hanbernate.guild.server.support;

import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/**
 * Generic Jackson entry point for BOM JSON.
 *
 * <p>Requests and large BOM definitions (such as the default selection tree)
 * are written as JSON text and deserialized through the same adapter, so the
 * field names and nesting are readable at the point of use. BOM syntax has no
 * JSON-array form: scalar lists are selected with a leaf marker and object
 * lists with a nested BOM object.</p>
 */
public final class BomJson {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    private BomJson() {
    }

    public static Bom read(String json) {
        if (json == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "BOM JSON must not be null");
        }
        try {
            return MAPPER.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "BOM JSON is invalid: " + failure.getMessage(), failure);
        }
    }
}
