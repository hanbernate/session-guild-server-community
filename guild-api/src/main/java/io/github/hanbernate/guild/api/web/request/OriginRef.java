package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Original origin of a relayed quest (hub extension).
 */
@Schema(description = "Original quest origin behind a relay")
public class OriginRef {

    @Schema(description = "Origin node id", example = "hub-dev")
    private String nodeId;

    @Schema(description = "Origin node name", example = "Dev box")
    private String nodeName;

    public OriginRef() {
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
        this.nodeName = nodeName;
    }
}
