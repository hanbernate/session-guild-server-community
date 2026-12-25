package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure discovery assembler: group filtering and workspace nesting.
 *
 * <p>No IO, no Reactor types and no response mapping. SQL column pruning has
 * already been applied by the table-scoped repositories; the controller applies
 * the caller's BOM to the wire response.</p>
 */
@Service
public class DefaultNodeDiscoveryService implements NodeDiscoveryService {

    @Override
    public AvailableNodesResult assemble(
            NodeQueryFilter filter,
            List<NodeProjection> nodes,
            List<WorkspaceProjection> workspaces
    ) {
        Map<String, List<WorkspaceView>> byNode = new HashMap<>();
        if (workspaces != null) {
            for (WorkspaceProjection workspace : workspaces) {
                byNode.computeIfAbsent(workspace.nodeId(), ignored -> new ArrayList<>())
                        .add(new WorkspaceView(
                                workspace.workspaceId(),
                                workspace.title(),
                                workspace.description(),
                                workspace.descriptionUpdatedAt()));
            }
        }
        List<NodeView> views = new ArrayList<>();
        if (nodes != null) {
            for (NodeProjection node : nodes) {
                if (filter != null && filter.groupId() != null
                        && !node.groups().contains(filter.groupId())) {
                    continue;
                }
                views.add(new NodeView(
                        node.id(),
                        node.name(),
                        node.description(),
                        node.groups(),
                        byNode.getOrDefault(node.id(), List.of())));
            }
        }
        return new AvailableNodesResult(views);
    }
}
