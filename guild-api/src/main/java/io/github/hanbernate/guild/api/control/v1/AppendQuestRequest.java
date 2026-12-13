package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Request of {@code POST /quests/{questId}/append}.
 */
@Schema(description = "Append a follow-up or open the next round")
public record AppendQuestRequest(
        @Schema(description = "Quest id; the path parameter is authoritative") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "Follow-up message") String message,
        @Schema(description = "Round being opened or steered", example = "2") Integer round,
        @Schema(description = "Optional reporting discipline", allowableValues = {"review", "unattended"})
        String mode,
        @Schema(description = "Files already uploaded to the target") List<FileDescriptor> files
) {

    public AppendQuestRequest {
        questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
        message = GuildIds.requireNonBlank(message, "message");
        if (round != null && round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        mode = QuestMode.validateOptional(mode);
        files = List.copyOf(files == null ? List.of() : files);
    }
}
