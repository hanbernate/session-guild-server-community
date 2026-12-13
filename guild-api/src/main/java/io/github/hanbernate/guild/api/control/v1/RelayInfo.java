package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Hub extension describing a relayed quest; the existing plugin ignores it.
 */
@Schema(description = "Hub relay metadata")
public record RelayInfo(
        @Schema(description = "Original origin node id") String originNodeId,
        @Schema(description = "Worker node id") String targetNodeId,
        @Schema(description = "Session id on the worker node") String targetSessionId
) {

    public RelayInfo {
        originNodeId = GuildIds.requireNodeId(originNodeId);
        targetNodeId = GuildIds.requireNodeId(targetNodeId);
        targetSessionId = GuildIds.blankToNull(targetSessionId);
    }
}
