package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * {@code quest.reported} frame relayed to the initiating node.
 */
@Schema(description = "SSE quest.reported frame")
public record QuestReportedEvent(
        @Schema(description = "Event type", example = "quest.reported") String type,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "Reported round", example = "1") int round,
        @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"}) String status,
        @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"}) String outcome,
        @Schema(description = "Report summary") String summary,
        @Schema(description = "Artifact paths") List<Artifact> artifacts,
        @Schema(description = "Report file descriptors") List<FileDescriptor> files,
        @Schema(description = "Report timestamp, Unix epoch milliseconds") Long reportedAt,
        @Schema(description = "Hub extension: summary was truncated") Boolean truncated
) implements GuildEvent {

    public QuestReportedEvent {
        type = type == null || type.isBlank()
                ? GuildEventType.QUEST_REPORTED.wireValue()
                : type;
        if (!GuildEventType.QUEST_REPORTED.wireValue().equals(type)) {
            throw new IllegalArgumentException("unexpected event type: " + type);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        status = GuildIds.requireNonBlank(status, "status");
        QuestOutcome.fromWire(status);
        if (outcome != null) {
            QuestOutcome.fromWire(outcome);
        }
        summary = summary == null ? "" : summary;
        if (reportedAt != null && reportedAt < 0) {
            throw new IllegalArgumentException("reportedAt must not be negative");
        }
        artifacts = List.copyOf(artifacts == null ? List.of() : artifacts);
        files = List.copyOf(files == null ? List.of() : files);
    }

    @Override
    public String eventName() {
        return type;
    }
}
