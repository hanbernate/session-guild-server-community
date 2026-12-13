package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of a cancel operation.
 */
@Schema(description = "Contractor turn cancelled")
public record CancelQuestResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "Whether a cancellation was requested") boolean cancelled
) {

    public CancelQuestResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }
}
