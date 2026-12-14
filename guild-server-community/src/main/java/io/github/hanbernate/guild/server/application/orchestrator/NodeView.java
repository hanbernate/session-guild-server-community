package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

import java.util.List;

/** One node in a discovery result. */
public record NodeView(
        String id,
        String name,
        String description,
        List<String> groups,
        List<WorkspaceView> workspaces
) {

    public NodeView {
        id = GuildIds.requireNodeId(id);
        name = name == null || name.isBlank() ? id : name;
        description = GuildIds.blankToNull(description);
        groups = groups == null ? List.of() : List.copyOf(groups);
        workspaces = workspaces == null ? List.of() : List.copyOf(workspaces);
    }
}
