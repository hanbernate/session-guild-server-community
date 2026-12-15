package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Guild Server extension describing a relayed commission; the existing plugin ignores it.
 */
@Schema(description = "Guild Server relay metadata")
public class RelayInfo {

    @Schema(description = "Original origin node id")
    @BomMapping("originNodeId")
    private String originNodeId;

    @Schema(description = "Worker node id")
    @BomMapping("targetNodeId")
    private String targetNodeId;

    public RelayInfo() {
    }

    public String getOriginNodeId() {
        return originNodeId;
    }

    public void setOriginNodeId(String originNodeId) {
        this.originNodeId = GuildIds.requireNodeId(originNodeId);
    }

    public String getTargetNodeId() {
        return targetNodeId;
    }

    public void setTargetNodeId(String targetNodeId) {
        this.targetNodeId = GuildIds.requireNodeId(targetNodeId);
    }
}
