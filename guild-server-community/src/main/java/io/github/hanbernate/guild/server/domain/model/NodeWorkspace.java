package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.time.Instant;

/**
 * One workspace in a node snapshot.
 *
 * <p>{@code id} is the internal {@code guild_workspace} primary key and is
 * never exposed on the wire. A newly reported workspace has a null id; rows
 * read from storage carry it so deletes can target the primary key.</p>
 */
public record NodeWorkspace(
        Long id,
        String workspaceId,
        String title,
        String description,
        Instant descriptionUpdatedAt
) {

    public NodeWorkspace {
        if (id != null && id <= 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "workspace id must be positive");
        }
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

    public NodeWorkspace(
            String workspaceId,
            String title,
            String description,
            Instant descriptionUpdatedAt
    ) {
        this(null, workspaceId, title, description, descriptionUpdatedAt);
    }
}
