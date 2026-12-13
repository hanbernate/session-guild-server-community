package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The guild server that relayed the quest. On the wire to a worker this is the
 * hub; the target stores report blobs under this node's peer namespace. The
 * worker receives tasks over a connection it opened itself, so it does not
 * verify the hub's key here.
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
