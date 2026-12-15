package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.GuildIds;

/** Original delegator, as the orchestrator sees it. */
public record CommissionClient(
        String nodeId,
        String nodeName,
        String description,
        String sessionId,
        String title
) {

    public CommissionClient {
        nodeId = GuildIds.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
        description = GuildIds.blankToNull(description);
        sessionId = GuildIds.blankToNull(sessionId);
        title = GuildIds.blankToNull(title);
    }
}
