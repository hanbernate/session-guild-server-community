package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** One workspace reported by a node. */
public record WorkspaceRegistration(String remoteId, String title) {

    public WorkspaceRegistration {
        remoteId = GuildIds.requireWorkspaceRemoteId(remoteId);
        title = GuildIds.blankToNull(title);
    }
}
