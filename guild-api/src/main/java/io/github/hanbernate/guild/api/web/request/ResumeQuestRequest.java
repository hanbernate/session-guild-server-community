package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /quests/{questId}/resume}.
 */
@Schema(description = "Wake or restore a contractor session")
public class ResumeQuestRequest {

    @Schema(description = "Quest id; the path parameter is authoritative")
    private String questId;

    @Schema(description = "Contractor session id")
    private String sessionId;

    public ResumeQuestRequest() {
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
