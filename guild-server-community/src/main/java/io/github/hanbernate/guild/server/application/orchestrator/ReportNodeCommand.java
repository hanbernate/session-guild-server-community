package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;

import java.util.List;

/** Command for {@code POST /node}. */
public record ReportNodeCommand(
        String nodeId,
        String name,
        String description,
        List<NodeWorkspace> workspaces
) {

    public ReportNodeCommand {
        name = name == null ? null : name.trim();
        description = description == null ? "" : description;
        workspaces = workspaces == null ? null : List.copyOf(workspaces);
    }
}
