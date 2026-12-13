package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The initiating session, carried for display and audit.
 */
@Schema(description = "Initiating client session")
public record ClientRef(
        @Schema(description = "Client session id") String sessionId,
        @Schema(description = "Client session title") String title
) {

    public ClientRef {
        sessionId = GuildIds.blankToNull(sessionId);
        title = GuildIds.blankToNull(title);
    }
}
