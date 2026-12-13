package io.github.hanbernate.guild.api.web.request;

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
public class Initiator {

    @Schema(description = "Peer node id; the hub when relayed", example = "guild-hub")
    private String nodeId;

    @Schema(description = "Display name", example = "Dev box (via Community Guild)")
    private String nodeName;

    @Schema(description = "Free-form description of the initiating peer")
    private String description;

    @Schema(description = "Original origin when relayed")
    private OriginRef origin;

    public Initiator() {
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = GuildIds.blankToNull(description);
    }

    public OriginRef getOrigin() {
        return origin;
    }

    public void setOrigin(OriginRef origin) {
        this.origin = origin;
    }
}
