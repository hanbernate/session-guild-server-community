package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One item of a batch status request.
 */
@Schema(description = "One quest to reconcile")
public class StatusQuery {

    @Schema(description = "Quest id", example = "q-1a2b3c4d")
    private String questId;

    @Schema(description = "Optional contractor session id")
    private String sessionId;

    public StatusQuery() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = GuildIds.requireQuestId(questId);
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = GuildIds.blankToNull(sessionId);
    }
}
