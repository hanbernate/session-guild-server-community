package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;

import java.util.List;

/**
 * Pure discovery assembler. The implementation is supplied by a racing lane;
 * this interface fixes the inputs, outputs and absence of IO/Mono.
 */
public interface NodeDiscoveryService {

    AvailableNodesResult assemble(
            NodeQueryFilter filter,
            List<NodeProjection> nodes,
            List<WorkspaceProjection> workspaces
    );
}
