package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Minimal node identity used in responses and SSE frames.
 */
@Schema(description = "A guild node reference")
public class NodeRef {

    @Schema(description = "Registered node id", example = "guild-hub")
    private String id;

    @Schema(description = "Human-readable node name", example = "Community Guild")
    private String name;

    public NodeRef() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = GuildIds.requireNodeId(id);
    }

    public String getName() {
        return name == null || name.isBlank() ? id : name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
