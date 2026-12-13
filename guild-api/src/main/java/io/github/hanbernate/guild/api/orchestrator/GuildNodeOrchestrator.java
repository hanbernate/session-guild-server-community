package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Workspace discovery.
 *
 * <p>Implementations live in the community and enterprise server modules; the
 * HTTP adapter only translates the DTOs. Errors use
 * {@link io.github.hanbernate.guild.api.error.GuildException}.</p>
 */
public interface GuildNodeOrchestrator {

    Mono<AvailableNodesResponse> availableNodes(GuildPrincipal caller, AvailableNodesRequest request);
}
