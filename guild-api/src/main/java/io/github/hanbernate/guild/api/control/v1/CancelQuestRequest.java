package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /quests/{questId}/cancel}.
 */
@Schema(description = "Cancel the contractor's active turn")
public record CancelQuestRequest(
        @Schema(description = "Quest id; the path parameter is authoritative") String questId,
        @Schema(description = "Contractor session id") String sessionId
) {

    public CancelQuestRequest {
        questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }
}
