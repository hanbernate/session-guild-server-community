package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of an append operation.
 */
@Schema(description = "Follow-up delivered to the contractor session")
public class AppendQuestResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Quest id")
    private String questId;

    @Schema(description = "Contractor session id")
    private String sessionId;

    @Schema(description = "Round that is now open", example = "2")
    private int round;

    public AppendQuestResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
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
        this.sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }

    public int getRound() {
        return round;
    }

    public void setRound(int round) {
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        this.round = round;
    }
}
