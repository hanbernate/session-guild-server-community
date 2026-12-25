package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/** Original delegator, as the orchestrator sees it. */
public record CommissionClient(
        String nodeId,
        String nodeName,
        String description,
        String sessionId,
        String title
) {

    public CommissionClient {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
        description = ValidationUtils.blankToNull(description);
        sessionId = ValidationUtils.blankToNull(sessionId);
        title = ValidationUtils.blankToNull(title);
    }
}
