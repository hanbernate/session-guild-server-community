package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * One worker node available to the caller, with its workspaces nested.
 */
@Schema(description = "An available worker node and its workspaces")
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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = GuildIds.requireNodeId(id);
    }

    public String getName() {
        return name == null || name.isBlank() ? id : name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getGroups() {
        return groups;
    }

    public void setGroups(List<String> groups) {
        if (groups == null) {
            this.groups = new ArrayList<>();
            return;
        }
        List<String> copy = new ArrayList<>(groups.size());
        for (String group : groups) {
            copy.add(GuildIds.requireGroupId(group));
        }
        this.groups = copy;
    }

    public List<Workspace> getWorkspaces() {
        return workspaces;
    }

    public void setWorkspaces(List<Workspace> workspaces) {
        this.workspaces = workspaces == null ? new ArrayList<>() : new ArrayList<>(workspaces);
    }
}
