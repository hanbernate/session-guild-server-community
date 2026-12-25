package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * One node in a discovery or admin result. Plugin and admin queries share this
 * shape: the common fields are always part of the node model, while the registry
 * metadata fields are selected only by the admin BOM. This is a JavaBean because
 * jsonbom maps the selected BOM fields into it; unselected fields stay null.
 */
@Getter
@Setter
public class NodeView {

    @BomMapping("id")
    private String id;

    @BomMapping("name")
    private String name;

    @BomMapping("description")
    private String description;

    @BomMapping("groups")
    private List<String> groups = new ArrayList<>();

    @BomMapping(value = "workspaces", genericType = WorkspaceView.class)
    private List<WorkspaceView> workspaces = new ArrayList<>();

    @BomMapping("enabled")
    private Boolean enabled;

    @BomMapping("origin")
    private Boolean origin;

    @BomMapping("worker")
    private Boolean worker;

    @BomMapping("available")
    private Boolean available;

    @BomMapping("reported")
    private Boolean reported;

    @BomMapping("publicKeyFingerprint")
    private String publicKeyFingerprint;

    @BomMapping(value = "profileUpdatedAt", valueHandler = DateTimeValueHandler.class)
    private String profileUpdatedAt;

    public NodeView() {
    }

    public NodeView(
            String id,
            String name,
            String description,
            List<String> groups,
            List<WorkspaceView> workspaces
    ) {
        this.id = id;
        this.name = name;
        this.description = description;
        setGroups(groups);
        setWorkspaces(workspaces);
    }
}
