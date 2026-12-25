package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Workspace discovery orchestration.
 *
 * <p>The implementation must call both table-scoped IO ports
 * ({@code NodeRepository} and {@code WorkspaceRepository}) for the
 * same filter/selection and start the two reads independently (for example
 * with {@code Mono.zip}); it then passes both results to the pure
 * {@code NodeDiscoveryService}. The workspace read is required when the BOM
 * selects workspaces. Orchestrator implementations own no business rules of
 * their own and must not read workspaces through the node repository. The
 * interface BOM is transformed to the upstream BOM before repository reads;
 * wire response mapping stays in the HTTP adapter.</p>
 */
public interface GuildNodeOrchestrator {

    Mono<AvailableNodesResult> availableNodes(
            Mono<AvailableNodesQuery> query,
            Mono<GuildPrincipal> caller
    );
}
