package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.time.Instant;

/** One workspace in a node snapshot. */
public record NodeWorkspace(
        String workspaceId,
        String title,
        String description,
        Instant descriptionUpdatedAt
) {

    public NodeWorkspace {
        workspaceId = ValidationUtils.requireWorkspaceId(workspaceId);
        title = title == null ? "" : title;
        description = description == null ? "" : description;
        if (title.length() > 200) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "workspace title must be at most 200 characters");
        }
        if (description.length() > 2048) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "workspace description must be at most 2048 characters");
        }
    }
}
