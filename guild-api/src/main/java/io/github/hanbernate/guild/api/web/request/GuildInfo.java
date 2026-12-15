package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The Guild Server that relayed the commission.
 *
 * <p>This is never accepted from a client: the Guild Server fills it from its own node
 * identity when it forwards the publish to a worker. The worker receives tasks
 * over a connection it opened itself, so it does not verify the Guild Server's key here.</p>
 */
@Schema(description = "Guild server information")
public class GuildInfo {

    @Schema(description = "Guild server node id", example = "guild-hub")
    private String nodeId;

    @Schema(description = "Guild server node name", example = "Community Guild")
    private String nodeName;

    @Schema(description = "Free-form guild description")
    private String description;

    public GuildInfo() {
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = GuildIds.requireNodeId(nodeId);
    }

    public String getNodeName() {
        return nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = GuildIds.blankToNull(nodeName);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = GuildIds.blankToNull(description);
    }
}
