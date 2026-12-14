package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Flux;

/**
 * Durable event stream for one authenticated origin node.
 */
public interface GuildEventOrchestrator {

    /**
     * @param lastEventId optional replay cursor from {@code Last-Event-ID}
     */
    Flux<GuildEvent> events(GuildPrincipal caller, String lastEventId);
}
