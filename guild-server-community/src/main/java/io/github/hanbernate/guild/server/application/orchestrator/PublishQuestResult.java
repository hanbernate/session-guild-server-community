package io.github.hanbernate.guild.server.application.orchestrator;

import java.util.List;

/** Result of a publish command; the adapter turns it into the wire response. */
public record PublishQuestResult(
        String questId,
        boolean duplicate,
        List<String> notes,
        String originNodeId,
        String targetNodeId
) {

    public PublishQuestResult {
        questId = io.github.hanbernate.guild.api.GuildIds.requireQuestId(questId);
        originNodeId = io.github.hanbernate.guild.api.GuildIds.requireNodeId(originNodeId);
        targetNodeId = io.github.hanbernate.guild.api.GuildIds.requireNodeId(targetNodeId);
        notes = notes == null ? List.of() : List.copyOf(notes);
    }
}
