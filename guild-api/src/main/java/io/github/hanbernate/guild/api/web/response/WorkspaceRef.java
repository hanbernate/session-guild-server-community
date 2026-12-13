package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The subset of a workspace returned in a publish response.
 */
@Schema(description = "Workspace identity in a publish response")
public class WorkspaceRef {

    @Schema(description = "Routing key or remote workspace id")
    private String id;

    @Schema(description = "Display title")
    private String title;

    public WorkspaceRef() {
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
}
