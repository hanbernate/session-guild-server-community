package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of an append operation.
 */
@Schema(description = "Follow-up delivered to the contractor session")
public record AppendQuestResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "Round that is now open", example = "2") int round
) {

    public AppendQuestResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
    }
}
