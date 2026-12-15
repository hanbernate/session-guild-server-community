package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.GuildIds;

/** Guild Server identity as the orchestrator sees it; never supplied by a caller. */
public record HubInfo(String nodeId, String nodeName, String description) {

    public HubInfo {
        nodeId = GuildIds.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
        description = GuildIds.blankToNull(description);
    }
}
