package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Durable event stream; the adapter frames each application event as SSE.
 */
public interface GuildEventOrchestrator {

    Flux<GuildStreamEvent> events(
            Mono<EventStreamQuery> query,
            Mono<GuildPrincipal> caller
    );
}
