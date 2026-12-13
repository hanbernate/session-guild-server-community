package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.response.ListWorkspacesResponse;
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

    /**
     * @param nodeIdFilter optional worker node id; {@code null} means all
     *                     online workers visible to the caller
     */
    Mono<ListWorkspacesResponse> listWorkspaces(GuildPrincipal caller, String nodeIdFilter);
}
