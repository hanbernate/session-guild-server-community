package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Who the target node believes is asking.
 *
 * <p>When the hub forwards a quest, {@code nodeId} is the hub (the target
 * stores report blobs under that peer's namespace) and {@code origin} carries
 * the original caller for display and audit.</p>
 */
@Schema(description = "Initiating peer as seen by the target node")
public record Initiator(
        @Schema(description = "Peer node id; the hub when relayed", example = "guild-hub") String nodeId,
        @Schema(description = "Display name", example = "Dev box (via Community Guild)") String nodeName,
        @Schema(description = "Advertised capabilities") Capabilities capabilities,
        @Schema(description = "Original origin when relayed") OriginRef origin
) {

    public Initiator {
        nodeId = GuildIds.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
    }
}
