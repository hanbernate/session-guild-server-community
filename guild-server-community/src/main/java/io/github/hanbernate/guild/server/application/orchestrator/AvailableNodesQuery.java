package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.Bom;

/** Filters and field selection for workspace discovery. */
public record AvailableNodesQuery(String nodeId, String groupId, Bom bom) {

    public AvailableNodesQuery {
        nodeId = GuildIds.blankToNull(nodeId);
        groupId = GuildIds.blankToNull(groupId);
    }

    public AvailableNodesQuery(String nodeId, String groupId) {
        this(nodeId, groupId, null);
    }
}
