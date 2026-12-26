package io.github.hanbernate.guild.server.admin.application;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.application.service.NodeRegistryService;
import io.github.hanbernate.guild.server.domain.model.NewNode;
import io.github.hanbernate.guild.server.domain.model.NodeFlagsUpdate;
import io.github.hanbernate.guild.server.domain.model.NodeKeyRotation;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Community admin node registry implementation.
 *
 * <p>All writes run in a JDBC transaction and reload the auth registry after
 * commit. Queries reuse the node/workspace ports and the shared
 * {@link NodeView} shape; BOM field selection happens in the admin controller.</p>
 */
@Component
public class NodeAdminOrchestratorImpl implements NodeAdminOrchestrator {

    private final NodeRepository nodeRepository;
    private final WorkspaceRepository workspaceRepository;
    private final NodeRegistryService registryService;
    private final NodeRegistry registry;
    private final PlatformTransactionManager transactionManager;
    private final Clock clock;

    public NodeAdminOrchestratorImpl(
            NodeRepository nodeRepository,
            WorkspaceRepository workspaceRepository,
            NodeRegistryService registryService,
            NodeRegistry registry,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        this.nodeRepository = nodeRepository;
        this.workspaceRepository = workspaceRepository;
        this.registryService = registryService;
        this.registry = registry;
        this.transactionManager = transactionManager;
        this.clock = clock;
    }

    @Override
    public Mono<AvailableNodesResult> queryNodes(Mono<Bom> selection) {
        Mono<Bom> request = selection.cache();
        return Mono.fromSupplier(nodeRepository::findAll)
                .flatMap(records -> workspaceRepository.findByNodeIds(nodeIdsOf(records), request)
                        .map(workspaces -> toResult(records, workspaces)))
                .cache();
    }

    @Override
    public Mono<NodeView> registerNode(Mono<RegisterNodeCommand> command) {
        return command.map(value -> {
            NewNode validated = registryService.validateRegistration(value, registry);
            Instant now = clock.instant();
            NodeRecord record = transaction().execute(status -> nodeRepository.insert(validated, now));
            registry.reload();
            return registryService.toNodeView(record, List.of());
        }).cache();
    }

    @Override
    public Mono<NodeView> rotatePublicKey(Mono<RotateNodePublicKeyCommand> command) {
        return command.map(value -> {
            NodeKeyRotation rotation = registryService.validateKeyRotation(value, registry);
            Instant now = clock.instant();
            NodeRecord record = transaction().execute(
                    status -> nodeRepository.replacePublicKey(rotation, now));
            registry.reload();
            return registryService.toNodeView(record, List.of());
        }).cache();
    }

    @Override
    public Mono<NodeView> updateNode(Mono<UpdateNodeCommand> command) {
        return command.map(value -> {
            NodeFlagsUpdate update = registryService.validateUpdate(value);
            Instant now = clock.instant();
            NodeRecord record = transaction().execute(
                    status -> nodeRepository.updateFlags(update, now));
            registry.reload();
            return registryService.toNodeView(record, List.of());
        }).cache();
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private static List<String> nodeIdsOf(List<NodeRecord> records) {
        return records.stream().map(NodeRecord::id).toList();
    }

    private AvailableNodesResult toResult(
            List<NodeRecord> records, Map<String, List<NodeWorkspace>> workspaces) {
        return new AvailableNodesResult(registryService.toNodeViews(records, workspaces));
    }
}
