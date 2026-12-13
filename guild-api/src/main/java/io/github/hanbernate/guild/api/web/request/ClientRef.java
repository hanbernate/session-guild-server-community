package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The initiating session, carried for display and audit.
 */
@Schema(description = "Initiating client session")
public class ClientRef {

    @Schema(description = "Client session id")
    private String sessionId;

    @Schema(description = "Client session title")
    private String title;

    public ClientRef() {
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = GuildIds.blankToNull(sessionId);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
    }
}
