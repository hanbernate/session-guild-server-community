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

    public WorkspaceDescriptor() {
    }

    public WorkspaceDescriptor(String id, String title) {
        setId(id);
        setTitle(title);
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
}
