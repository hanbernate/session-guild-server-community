package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/** Workspace discovery; the adapter maps filters and result fields. */
public interface GuildNodeOrchestrator {

    Mono<AvailableNodesResult> availableNodes(
            Mono<AvailableNodesQuery> query,
            Mono<GuildPrincipal> caller
    );
}
