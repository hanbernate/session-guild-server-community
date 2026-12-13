package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Original origin of a relayed quest (hub extension).
 */
@Schema(description = "Original quest origin behind a relay")
public record OriginRef(
        @Schema(description = "Origin node id", example = "hub-dev") String nodeId,
        @Schema(description = "Origin node name", example = "Dev box") String nodeName
) {

    public OriginRef {
        nodeId = GuildIds.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
    }
}
