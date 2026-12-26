package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.service.NodeDiscoveryService;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomAdapter;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Discovery orchestration: two independent table-scoped reads feeding the pure
 * {@link NodeDiscoveryService}.
 *
 * <p>The interface BOM is transformed into the upstream BOM before repository
 * IO. Wire response mapping stays in the HTTP adapter.</p>
 */
@Component
public class NodeDiscoveryOrchestrator implements GuildNodeOrchestrator {

    private final NodeRepository nodeRepository;
    private final WorkspaceRepository workspaceRepository;
    private final NodeDiscoveryService discoveryService;
    private final BomAdapter bomAdapter;

    public NodeDiscoveryOrchestrator(
            NodeRepository nodeRepository,
            WorkspaceRepository workspaceRepository,
            NodeDiscoveryService discoveryService,
            BomAdapter bomAdapter
    ) {
        this.nodeRepository = nodeRepository;
        this.workspaceRepository = workspaceRepository;
        this.discoveryService = discoveryService;
        this.bomAdapter = bomAdapter;
    }

    @Override
    public Mono<AvailableNodesResult> availableNodes(
            Mono<AvailableNodesQuery> query,
            Mono<GuildPrincipal> caller
    ) {
        Mono<AvailableNodesQuery> request = query.cache();
        Mono<NodeQueryFilter> filter = request
                .map(value -> new NodeQueryFilter(value.nodeId(), value.groupId()))
                .cache();
        Mono<Bom> upstreamSelection = request.map(AvailableNodesQuery::bom)
                .map(bom -> bomAdapter.transformBom(bom, AvailableNodesResult.class))
                .cache();

        Mono<List<NodeProjection>> nodes = nodeRepository.findAvailable(filter, upstreamSelection);
        Mono<List<WorkspaceProjection>> workspaces =
                workspaceRepository.findAvailable(filter, upstreamSelection);
        return Mono.zip(nodes, workspaces, filter)
                .map(values -> discoveryService.assemble(
                        values.getT3(), values.getT1(), values.getT2()))
                .cache();
    }
}
