package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.WorkspaceKey;

/** One workspace in a discovery result, before the wire routing key is built. */
public record WorkspaceView(
        WorkspaceKey key,
        String title,
        String description,
        String descriptionUpdatedAt
) {

    public WorkspaceView {
        if (key == null) {
            throw new IllegalArgumentException("workspace key is required");
        }
        title = title == null ? "" : title;
        description = description == null ? "" : description;
        descriptionUpdatedAt = GuildIds.blankToNull(descriptionUpdatedAt);
    }

    public WorkspaceView(WorkspaceKey key, String title) {
        this(key, title, "", null);
    }
}
