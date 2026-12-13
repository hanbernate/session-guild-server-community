package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Hub extension describing a relayed quest; the existing plugin ignores it.
 */
@Schema(description = "Hub relay metadata")
public class RelayInfo {

    @Schema(description = "Original origin node id")
    @BomMapping("originNodeId")
    private String originNodeId;

    @Schema(description = "Worker node id")
    @BomMapping("targetNodeId")
    private String targetNodeId;

    @Schema(description = "Session id on the worker node")
    @BomMapping("targetSessionId")
    private String targetSessionId;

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

    public String getTargetSessionId() {
        return targetSessionId;
    }

    public void setTargetSessionId(String targetSessionId) {
        this.targetSessionId = GuildIds.blankToNull(targetSessionId);
    }
}
