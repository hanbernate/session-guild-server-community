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

    @Schema(description = "Optional group filter; only nodes in this group are returned",
            example = "render-team")
    private String group;

    @Schema(description = "jsonbom field selection tree; keys are response field names",
            example = """
                    {
                      "nodes": {
                        "id": "",
                        "name": "",
                        "description": "",
                        "groups": [],
                        "workspaces": {
                          "id": "",
                          "title": "",
                          "description": "",
                          "descriptionUpdatedAt": ""
                        }
                      }
                    }
                    """)
    private Bom bom;

    public AvailableNodesRequest() {
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId == null || nodeId.isBlank() ? null : GuildIds.requireNodeId(nodeId);
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        String normalized = GuildIds.blankToNull(group);
        this.group = normalized == null ? null : GuildIds.requireGroupId(normalized);
    }

    public Bom getBom() {
        return bom;
    }

    public void setBom(Bom bom) {
        this.bom = bom;
    }
}
