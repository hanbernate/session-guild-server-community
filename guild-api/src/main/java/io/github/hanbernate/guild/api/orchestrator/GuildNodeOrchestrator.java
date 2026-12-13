package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.response.HealthResponse;
import io.github.hanbernate.guild.api.web.response.IdentityResponse;
import io.github.hanbernate.guild.api.web.response.ListWorkspacesResponse;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Identity, basic liveness and workspace discovery.
 *
 * <p>Implementations live in the community and enterprise server modules; the
 * HTTP adapter only translates the DTOs. Errors use
 * {@link io.github.hanbernate.guild.api.error.GuildException}.</p>
 */
public interface GuildNodeOrchestrator {

    Mono<IdentityResponse> identity();

    /**
     * Basic liveness only, used for signature pairing. It must not inspect
     * remote node health or drive availability decisions.
     */
    Mono<HealthResponse> health(GuildPrincipal caller);

    /**
     * @param nodeIdFilter optional worker node id; {@code null} means all
     *                     online workers visible to the caller
     */
    Mono<ListWorkspacesResponse> listWorkspaces(GuildPrincipal caller, String nodeIdFilter);
}
