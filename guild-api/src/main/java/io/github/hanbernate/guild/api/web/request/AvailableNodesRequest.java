package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Query for {@code POST /availableNodes}.
 *
 * <p>{@code bom} is the jsonbom field-selection tree; the response only fills
 * the fields whose keys appear in it. Filters are ordinary fields outside the
 * BOM.</p>
 */
@Schema(description = "On-demand query for available nodes and their workspaces")
public class AvailableNodesRequest {

    @Schema(description = "Optional node id filter", example = "winbox")
    private String nodeId;

    @Schema(description = "jsonbom field selection tree")
    private Bom bom;

    public AvailableNodesRequest() {
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId == null || nodeId.isBlank() ? null : GuildIds.requireNodeId(nodeId);
    }

    public Bom getBom() {
        return bom;
    }

    public void setBom(Bom bom) {
        this.bom = bom;
    }
}
