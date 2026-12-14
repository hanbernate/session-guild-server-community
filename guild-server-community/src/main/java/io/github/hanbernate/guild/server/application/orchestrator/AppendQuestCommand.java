package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.FileRef;

import java.util.List;

/** Command to append a follow-up or open the next round. */
public record AppendQuestCommand(
        String questId,
        String message,
        int round,
        List<FileRef> files
) {

    public AppendQuestCommand {
        questId = GuildIds.requireQuestId(questId);
        message = GuildIds.requireNonBlank(message, "message");
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive: " + round);
        }
        files = files == null ? List.of() : List.copyOf(files);
    }
}
