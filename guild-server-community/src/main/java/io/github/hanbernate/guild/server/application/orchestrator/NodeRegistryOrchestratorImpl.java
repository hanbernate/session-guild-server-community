package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.application.service.NodeReportPlan;
import io.github.hanbernate.guild.server.application.service.NodeReportService;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;

/**
 * Plugin-facing node profile reporting: planning, transactional full
 * replacement of profile and workspace snapshot, then auth registry reload.
 *
 * <p>The signed caller is never bypassed: {@link NodeReportService} rejects a
 * body identity that differs from the principal before any IO happens.</p>
 */
@Component
public class NodeRegistryOrchestratorImpl implements GuildNodeRegistryOrchestrator {

    private final NodeReportService reportService;
    private final NodeRepository nodeRepository;
    private final WorkspaceRepository workspaceRepository;
    private final NodeRegistry registry;
    private final TransactionBoundary transaction;
    private final Clock clock;

    public NodeRegistryOrchestratorImpl(
            NodeReportService reportService,
            NodeRepository nodeRepository,
            WorkspaceRepository workspaceRepository,
            NodeRegistry registry,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        this.reportService = reportService;
        this.nodeRepository = nodeRepository;
        this.workspaceRepository = workspaceRepository;
        this.registry = registry;
        this.transaction = new TransactionBoundary(transactionManager);
        this.clock = clock;
    }

    @Override
    public Mono<NodeReportResult> reportNode(
            Mono<ReportNodeCommand> command,
            Mono<GuildPrincipal> caller
    ) {
        return Mono.zip(command, caller)
                .map(values -> reportService.plan(values.getT1(), values.getT2(), clock.instant()))
                .flatMap(plan -> transaction.run(writePlan(plan)))
                .doOnNext(ignored -> registry.reload())
                .cache();
    }

    private Mono<NodeReportResult> writePlan(NodeReportPlan plan) {
        NodeSnapshot snapshot = plan.snapshot();
        Instant now = plan.result().updatedAt();
        Mono<?> profile = nodeRepository.updateProfile(
                Mono.just(snapshot.nodeId()),
                Mono.just(snapshot.name()),
                Mono.just(snapshot.description()),
                Mono.just(now));
        Mono<Void> workspaces = workspaceRepository.replaceSnapshot(
                Mono.just(snapshot.nodeId()),
                Mono.just(snapshot.workspaces()),
                Mono.just(now));
        return profile.then(workspaces).thenReturn(plan.result());
    }
}
