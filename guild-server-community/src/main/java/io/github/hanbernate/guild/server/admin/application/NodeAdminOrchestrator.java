package io.github.hanbernate.guild.server.admin.application;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.jsonbom.api.Bom;
import reactor.core.publisher.Mono;

/**
 * Community-only admin node operations. This interface is not part of the
 * plugin-facing {@code guild-api} contract.
 *
 * <p>The implementation is the transaction and IO boundary. It uses the shared
 * {@link NodeView}/{@code WorkspaceView} shape and the caller's BOM; admin and
 * plugin differ only in which fields the BOM selects. There is no server-side
 * default BOM.</p>
 */
public interface NodeAdminOrchestrator {

    /** All registered nodes, including disabled and non-worker nodes, BOM-selected. */
    Mono<AvailableNodesResult> queryNodes(Mono<Bom> selection);

    Mono<NodeView> registerNode(Mono<RegisterNodeCommand> command);

    Mono<NodeView> rotatePublicKey(Mono<RotateNodePublicKeyCommand> command);

    Mono<NodeView> updateNode(Mono<UpdateNodeCommand> command);
}
