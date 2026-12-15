package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Write side of the commission CQRS split.
 *
 * <p>Inputs and outputs are orchestration commands/results, never web DTOs.
 * The HTTP adapter owns the wire mapping. Every argument is a signal so an
 * absent body is an empty {@code Mono}.</p>
 */
public interface GuildCommissionCommandOrchestrator {

    Mono<PublishCommissionResult> publish(
            Mono<PublishCommissionCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<Void> append(
            Mono<AppendCommissionCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<Void> report(
            Mono<ReportCommissionCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<ResumeCommissionResult> resume(
            Mono<ResumeCommissionCommand> command,
            Mono<GuildPrincipal> caller
    );
}
