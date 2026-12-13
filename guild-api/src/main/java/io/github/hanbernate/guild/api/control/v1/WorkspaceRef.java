package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The subset of a workspace returned in a publish response.
 */
@Schema(description = "Workspace identity in a publish response")
public record WorkspaceRef(
        @Schema(description = "Routing key or remote workspace id") String id,
        @Schema(description = "Display title") String title
) {

    public WorkspaceRef {
        id = GuildIds.requireNonBlank(id, "workspace id");
        title = title == null ? "" : title;
    }
}
