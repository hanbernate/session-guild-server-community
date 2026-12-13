package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Minimal node identity used in responses and SSE frames.
 */
@Schema(description = "A guild node reference")
public record NodeRef(
        @Schema(description = "Registered node id", example = "guild-hub") String id,
        @Schema(description = "Human-readable node name", example = "Community Guild") String name
) {

    public NodeRef {
        id = GuildIds.requireNodeId(id);
        name = name == null || name.isBlank() ? id : name;
    }
}
