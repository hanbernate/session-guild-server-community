package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of a resume operation.
 */
@Schema(description = "Contractor session resumed")
public record ResumeQuestResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "Whether an archived session was unarchived") boolean restored,
        @Schema(description = "Whether the wake-up message was delivered") boolean delivered
) {

    public ResumeQuestResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }
}
