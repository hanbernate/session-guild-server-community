package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Workspace registration from a node to the Guild Server; command in, result out.
 */
public interface GuildWorkspaceOrchestrator {

    Mono<WorkspaceRegistrationResult> register(
            Mono<RegisterWorkspacesCommand> command,
            Mono<GuildPrincipal> caller
    );
}
