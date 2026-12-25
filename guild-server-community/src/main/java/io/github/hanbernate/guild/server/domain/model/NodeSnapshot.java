package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.util.List;

/** Validated self-report snapshot that can replace a node's profile and workspaces. */
public record NodeSnapshot(
        String nodeId,
        String name,
        String description,
        List<NodeWorkspace> workspaces
) {

    public NodeSnapshot {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        name = name == null ? null : name.trim();
        if (name == null || name.isBlank() || name.length() > 200) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "name must not be blank and at most 200 characters");
        }
        description = description == null ? "" : description;
        if (description.length() > 2048) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "description must be at most 2048 characters");
        }
        workspaces = workspaces == null ? List.of() : List.copyOf(workspaces);
    }
}
