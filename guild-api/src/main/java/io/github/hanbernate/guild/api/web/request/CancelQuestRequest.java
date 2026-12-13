package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /quests/{questId}/cancel}.
 */
@Schema(description = "Cancel the contractor's active turn")
public class CancelQuestRequest {

    @Schema(description = "Quest id; the path parameter is authoritative")
    private String questId;

    @Schema(description = "Contractor session id")
    private String sessionId;

    public CancelQuestRequest() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }
}
