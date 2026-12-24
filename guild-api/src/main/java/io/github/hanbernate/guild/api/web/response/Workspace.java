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

    @Schema(description = "Workspace description", example = "Video rendering workspace")
    @BomMapping("description")
    private String description;

    @Schema(description = "UTC ISO-8601 timestamp when the description was last changed",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping("descriptionUpdatedAt")
    private String descriptionUpdatedAt;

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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public String getDescriptionUpdatedAt() {
        return descriptionUpdatedAt;
    }

    public void setDescriptionUpdatedAt(String descriptionUpdatedAt) {
        this.descriptionUpdatedAt = GuildIds.blankToNull(descriptionUpdatedAt);
    }

    public static Workspace of(String nodeId, String remoteId, String title) {
        return of(nodeId, remoteId, title, "", null);
    }

    public static Workspace of(
            String nodeId,
            String remoteId,
            String title,
            String description,
            String descriptionUpdatedAt
    ) {
        Workspace workspace = new Workspace();
        workspace.setId(GuildIds.workspaceId(nodeId, remoteId));
        workspace.setTitle(title);
        workspace.setDescription(description);
        workspace.setDescriptionUpdatedAt(descriptionUpdatedAt);
        return workspace;
    }

    public static Workspace fromKey(WorkspaceKey key, String title) {
        return fromKey(key, title, "", null);
    }

    public static Workspace fromKey(
            WorkspaceKey key,
            String title,
            String description,
            String descriptionUpdatedAt
    ) {
        return of(key.nodeId(), key.remoteId(), title, description, descriptionUpdatedAt);
    }

    public WorkspaceKey key() {
        return GuildIds.parseWorkspaceId(id);
    }
}
