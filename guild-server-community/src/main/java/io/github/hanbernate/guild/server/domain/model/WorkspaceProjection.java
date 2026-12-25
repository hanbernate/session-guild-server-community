package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/** One workspace row read for discovery. */
public record WorkspaceProjection(
        String nodeId,
        String workspaceId,
        String title,
        String description,
        String descriptionUpdatedAt
) {

    public WorkspaceProjection {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        workspaceId = ValidationUtils.requireWorkspaceId(workspaceId);
        title = title == null ? "" : title;
        description = description == null ? "" : description;
    }
}
