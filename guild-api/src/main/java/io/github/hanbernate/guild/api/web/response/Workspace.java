package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One workspace exposed by a worker node.
 *
 * <p>A workspace belongs to the node that lists it, so node identity lives on
 * {@link AvailableNode}, not here. {@code id} is the routing key
 * {@code nodeId/remoteId}; the node part is the parent node and the rest is
 * the workspace id inside that worker.</p>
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

    public static Workspace of(String nodeId, String remoteId, String title) {
        Workspace workspace = new Workspace();
        workspace.setId(GuildIds.workspaceId(nodeId, remoteId));
        workspace.setTitle(title);
        return workspace;
    }

    public static Workspace fromKey(WorkspaceKey key, String title) {
        return of(key.nodeId(), key.remoteId(), title);
    }

    public WorkspaceKey key() {
        return GuildIds.parseWorkspaceId(id);
    }
}
