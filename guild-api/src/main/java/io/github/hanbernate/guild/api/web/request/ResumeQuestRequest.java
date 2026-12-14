package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /quests/{questId}/resume}.
 *
 * <p>Carries no session id: the receiver resolves the contractor session from
 * {@code questId} in its own ledger, so a caller cannot wake someone else's
 * session.</p>
 */
@Schema(description = "Wake or restore a contractor session")
public class ResumeQuestRequest {

    @Schema(description = "Quest id; the path parameter is authoritative")
    private String questId;

    public ResumeQuestRequest() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
    }
}
