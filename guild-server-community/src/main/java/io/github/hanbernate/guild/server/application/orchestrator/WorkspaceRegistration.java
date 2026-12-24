package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** One workspace reported by a node. */
public record WorkspaceRegistration(
        String remoteId,
        String title,
        String description,
        String descriptionUpdatedAt
) {

    public WorkspaceRegistration {
        remoteId = GuildIds.requireWorkspaceRemoteId(remoteId);
        title = GuildIds.blankToNull(title);
        description = description == null ? "" : description;
        descriptionUpdatedAt = GuildIds.blankToNull(descriptionUpdatedAt);
    }

    public WorkspaceRegistration(String remoteId, String title) {
        this(remoteId, title, "", null);
    }
}
