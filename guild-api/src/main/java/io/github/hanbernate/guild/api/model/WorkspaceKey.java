package io.github.hanbernate.guild.api.model;

import io.github.hanbernate.guild.api.GuildIds;

/**
 * The two halves of a Guild Server workspace id: {@code nodeId/remoteId}.
 */
public record WorkspaceKey(String nodeId, String remoteId) {

    public WorkspaceKey {
        nodeId = GuildIds.requireNodeId(nodeId);
        remoteId = GuildIds.requireWorkspaceRemoteId(remoteId);
    }

    /** Routing key used in {@code GET /workspaces} and publish requests. */
    public String id() {
        return nodeId + "/" + remoteId;
    }

    @Override
    public String toString() {
        return id();
    }
}
