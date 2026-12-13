package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /quests}, mapped by jsonbom.
 */
@Schema(description = "Quests matching the query")
public class QuestsQueryResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @BomMapping("quests")
    @Schema(description = "Quests owned by the caller")
    private List<QuestStatusResponse> quests = new ArrayList<>();

    public QuestsQueryResponse() {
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

    public List<QuestStatusResponse> getQuests() {
        return quests;
    }

    public void setQuests(List<QuestStatusResponse> quests) {
        this.quests = quests == null ? new ArrayList<>() : new ArrayList<>(quests);
    }
}
