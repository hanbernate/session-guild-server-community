package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One item of a batch status request.
 */
@Schema(description = "One quest to reconcile")
public record StatusQuery(
        @Schema(description = "Quest id", example = "q-1a2b3c4d") String questId,
        @Schema(description = "Optional contractor session id") String sessionId
) {

    public StatusQuery {
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.blankToNull(sessionId);
    }
}
