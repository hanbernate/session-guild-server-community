package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * One worker node available to the caller, with its workspaces nested.
 */
@Schema(description = "An available worker node and its workspaces")
@Getter
@Setter
public class AvailableNode {

    @BomMapping("id")
    @Schema(description = "Registered node id", example = "winbox")
    private String id;

    @BomMapping("name")
    @Schema(description = "Human-readable node name", example = "Render box")
    private String name;

    @BomMapping("description")
    @Schema(description = "Free-form node description")
    private String description;

    @BomMapping("groups")
    @Schema(description = "Groups this node belongs to")
    private List<String> groups = new ArrayList<>();

    @BomMapping("workspaces")
    @Schema(description = "Workspaces the caller may operate on this node")
    private List<Workspace> workspaces = new ArrayList<>();

    public AvailableNode() {
    }
}
