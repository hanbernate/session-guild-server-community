package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /quests/{questId}/resume}.
 */
@Schema(description = "Wake or restore a contractor session")
public record ResumeQuestRequest(
        @Schema(description = "Quest id; the path parameter is authoritative") String questId,
        @Schema(description = "Contractor session id") String sessionId
) {

    public ResumeQuestRequest {
        questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }
}
