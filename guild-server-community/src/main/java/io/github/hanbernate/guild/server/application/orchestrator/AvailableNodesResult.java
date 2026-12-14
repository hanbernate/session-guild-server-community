package io.github.hanbernate.guild.server.application.orchestrator;

import java.util.List;

/** Result of workspace discovery. */
public record AvailableNodesResult(List<NodeView> nodes) {

    public AvailableNodesResult {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
    }
}
