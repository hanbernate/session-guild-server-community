package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.model.QuestStatus;

import java.util.List;

/**
 * Read model of one quest plus its current round.
 *
 * <p>Only the columns the caller requested are present; the rest are null/empty.
 * JSON and wire enums are decoded at the persistence boundary, so the query
 * orchestrator and its assembler do not depend on Jackson.</p>
 */
public record QuestProjection(
        String questId,
        QuestStatus status,
        int roundNo,
        String summary,
        QuestOutcome outcome,
        List<ArtifactRef> artifacts,
        List<FileRef> files,
        String title,
        String groupId,
        String accessMode
) {

    public QuestProjection {
        artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        files = files == null ? List.of() : List.copyOf(files);
    }
}
