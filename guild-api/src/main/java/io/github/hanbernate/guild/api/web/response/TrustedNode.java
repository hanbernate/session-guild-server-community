package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One node trusted by the requesting node.
 *
 * <p>Which nodes appear here is decided by the hub after authenticating the
 * caller. A relay client uses these entries to pick a workspace; it does not
 * verify the workers directly, so no public key is returned.</p>
 */
@Schema(description = "A node trusted by the requesting node")
public class TrustedNode {

    @Schema(description = "Registered node id", example = "winbox")
    private String id;

    @Schema(description = "Human-readable node name", example = "Render box")
    private String name;

    @Schema(description = "Free-form node description")
    private String description;

    public TrustedNode() {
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
