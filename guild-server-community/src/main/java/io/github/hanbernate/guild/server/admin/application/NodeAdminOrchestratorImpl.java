package io.github.hanbernate.guild.server.admin.application;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.application.service.NodeRegistryService;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.util.List;
import java.util.Map;

/**
 * Community admin node registry implementation.
 *
 * <p>Write ports are reactive and idempotent; no transaction spans them, and
 * the auth registry is reloaded after each successful write so signature
 * verification converges on retry.</p>
 */
@Component
public class NodeAdminOrchestratorImpl implements NodeAdminOrchestrator {

    private final NodeRepository nodeRepository;
    private final WorkspaceRepository workspaceRepository;
    private final NodeRegistryService registryService;
    private final NodeRegistry registry;
    private final Clock clock;

    public NodeAdminOrchestratorImpl(
            NodeRepository nodeRepository,
            WorkspaceRepository workspaceRepository,
            NodeRegistryService registryService,
            NodeRegistry registry,
            Clock clock
    ) {
        this.nodeRepository = nodeRepository;
        this.workspaceRepository = workspaceRepository;
        this.registryService = registryService;
        this.registry = registry;
        this.clock = clock;
    }

    @Override
    public Mono<AvailableNodesResult> queryNodes(Mono<Bom> selection) {
        Mono<Bom> request = selection.cache();
        return nodeRepository.findAll()
                .flatMap(records -> workspaceRepository.findByNodeIds(
                                Mono.just(nodeIdsOf(records)), request)
                        .map(workspaces -> toResult(records, workspaces)))
                .cache();
    }

    @Override
    public Mono<NodeView> registerNode(Mono<RegisterNodeCommand> command) {
        return command.map(value -> registryService.validateRegistration(value, registry))
                .flatMap(validated -> nodeRepository.insert(
                        Mono.just(validated), Mono.just(clock.instant())))
                .map(record -> registryService.toNodeView(record, List.of()))
                .doOnNext(ignored -> registry.reload())
                .cache();
    }

    @Override
    public Mono<NodeView> rotatePublicKey(Mono<RotateNodePublicKeyCommand> command) {
        return command.map(value -> registryService.validateKeyRotation(value, registry))
                .flatMap(rotation -> nodeRepository.replacePublicKey(
                        Mono.just(rotation), Mono.just(clock.instant())))
                .map(record -> registryService.toNodeView(record, List.of()))
                .doOnNext(ignored -> registry.reload())
                .cache();
    }

    @Override
    public Mono<NodeView> updateNode(Mono<UpdateNodeCommand> command) {
        return command.map(value -> registryService.validateUpdate(value))
                .flatMap(update -> nodeRepository.updateFlags(
                        Mono.just(update), Mono.just(clock.instant())))
                .map(record -> registryService.toNodeView(record, List.of()))
                .doOnNext(ignored -> registry.reload())
                .cache();
    }

    private static List<String> nodeIdsOf(List<NodeRecord> records) {
        return records.stream().map(NodeRecord::id).toList();
    }

    private AvailableNodesResult toResult(
            List<NodeRecord> records, Map<String, List<NodeWorkspace>> workspaces) {
        return new AvailableNodesResult(registryService.toNodeViews(records, workspaces));
    }
}
