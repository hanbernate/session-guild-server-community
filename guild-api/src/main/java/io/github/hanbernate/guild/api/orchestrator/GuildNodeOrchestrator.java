package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Workspace discovery.
 *
 * <p>Implementations return the business payload only: the HTTP adapter in
 * {@code GuildControlController} wraps it in the response envelope. Errors use
 * {@link io.github.hanbernate.guild.api.error.GuildException}.</p>
 */
public interface GuildNodeOrchestrator {

    Mono<AvailableNodesResponse.Data> availableNodes(GuildPrincipal caller, AvailableNodesRequest request);
}
