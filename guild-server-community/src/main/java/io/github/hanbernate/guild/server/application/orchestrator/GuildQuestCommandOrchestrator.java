package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Write side of the quest CQRS split.
 *
 * <p>Inputs and outputs are orchestration commands/results, never web DTOs.
 * The HTTP adapter owns the wire mapping. Every argument is a signal so an
 * absent body is an empty {@code Mono}.</p>
 */
public interface GuildQuestCommandOrchestrator {

    Mono<PublishQuestResult> publish(
            Mono<PublishQuestCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<Void> append(
            Mono<AppendQuestCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<Void> report(
            Mono<ReportQuestCommand> command,
            Mono<GuildPrincipal> caller
    );

    Mono<ResumeQuestResult> resume(
            Mono<ResumeQuestCommand> command,
            Mono<GuildPrincipal> caller
    );
}
