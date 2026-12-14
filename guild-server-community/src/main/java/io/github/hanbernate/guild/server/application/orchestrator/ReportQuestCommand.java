package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.QuestOutcome;

import java.util.List;

/** Command to report one round from the receiving node. */
public record ReportQuestCommand(
        String questId,
        int round,
        QuestOutcome outcome,
        String summary,
        List<ArtifactRef> artifacts,
        List<FileRef> files,
        boolean truncated
) {

    public ReportQuestCommand {
        questId = GuildIds.requireQuestId(questId);
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive: " + round);
        }
        if (outcome == null) {
            throw new IllegalArgumentException("outcome is required");
        }
        summary = summary == null ? "" : summary;
        artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        files = files == null ? List.of() : List.copyOf(files);
    }
}
