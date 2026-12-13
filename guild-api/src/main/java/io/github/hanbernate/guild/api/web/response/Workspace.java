package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One workspace exposed by a worker node.
 *
 * <p>{@code id} is the routing key {@code nodeId/remoteId}. {@code nodeId},
 * {@code nodeName} and {@code remoteId} are hub extensions; a direct peer may
 * return only {@code id} and {@code title}.</p>
 */
@Schema(description = "A workspace exposed by a guild node")
public class Workspace {

    @Schema(description = "Routing key nodeId/remoteId",
            example = "winbox/6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    @BomMapping("id")
    private String id;

    @Schema(description = "Display title", example = "Rendering pipeline")
    @BomMapping("title")
    private String title;

    @Schema(description = "Worker node id", example = "winbox")
    @BomMapping("nodeId")
    private String nodeId;

    @Schema(description = "Worker node name", example = "Render box")
    @BomMapping("nodeName")
    private String nodeName;

    @Schema(description = "Workspace id inside the worker",
            example = "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    @BomMapping("remoteId")
    private String remoteId;

    public Workspace() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = GuildIds.requireNonBlank(id, "workspace id");
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        if (nodeId != null) {
            GuildIds.requireNodeId(nodeId);
        }
        this.nodeId = nodeId;
    }

    public String getNodeName() {
        return nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getRemoteId() {
        return remoteId;
    }

    public void setRemoteId(String remoteId) {
        if (remoteId != null) {
            GuildIds.requireWorkspaceRemoteId(remoteId);
        }
        this.remoteId = remoteId;
    }

    public static Workspace of(String nodeId, String nodeName, String remoteId, String title) {
        Workspace workspace = new Workspace();
        workspace.setId(GuildIds.workspaceId(nodeId, remoteId));
        workspace.setNodeId(nodeId);
        workspace.setNodeName(nodeName);
        workspace.setRemoteId(remoteId);
        workspace.setTitle(title);
        return workspace;
    }

    public static Workspace fromKey(WorkspaceKey key, String nodeName, String title) {
        return of(key.nodeId(), nodeName, key.remoteId(), title);
    }

    public WorkspaceKey key() {
        return GuildIds.parseWorkspaceId(id);
    }

    /** Cross-field consistency check after Jackson has populated the bean. */
    public void validate() {
        if (nodeId != null && remoteId != null && !id.equals(nodeId + "/" + remoteId)) {
            throw new IllegalArgumentException("workspace id does not match nodeId/remoteId: " + id);
        }
    }
}
