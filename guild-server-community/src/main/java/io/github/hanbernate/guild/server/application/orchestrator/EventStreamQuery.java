package io.github.hanbernate.guild.server.application.orchestrator;

/** Query for the durable event stream; the cursor is optional. */
public record EventStreamQuery(String lastEventId) {

    public EventStreamQuery {
        lastEventId = io.github.hanbernate.guild.api.ValidationUtils.blankToNull(lastEventId);
    }
}
