package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One workspace a node exposes to the Guild Server.
 *
 * <p>The shape mirrors the plugin's own {@code GET /workspaces} response:
 * {@code id} is the workspace id inside that node, {@code title} is display
 * text only. Paths are never sent.</p>
 */
@Schema(description = "One workspace exposed by a node")
public class WorkspaceDescriptor {

    @Schema(description = "Workspace id inside the node", example = "6b0e6f0e-...")
    private String id;

    @Schema(description = "Display title", example = "渲染管线")
    private String title;

    @Schema(description = "Workspace description; empty when the node did not provide one",
            example = "视频渲染工作区")
    private String description;

    @Schema(description = "UTC ISO-8601 timestamp when the description was last changed",
            example = "2026-12-20T00:00:00.000Z")
    private String descriptionUpdatedAt;

    public WorkspaceDescriptor() {
    }

    public WorkspaceDescriptor(String id, String title) {
        this(id, title, null, null);
    }

    public WorkspaceDescriptor(String id, String title, String description, String descriptionUpdatedAt) {
        setId(id);
        setTitle(title);
        setDescription(description);
        setDescriptionUpdatedAt(descriptionUpdatedAt);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = GuildIds.requireWorkspaceRemoteId(id);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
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
}
