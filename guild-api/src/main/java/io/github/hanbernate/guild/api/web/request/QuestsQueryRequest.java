package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Query for {@code POST /quests}.
 *
 * <p>Quests are addressed by id only: the request is the id list plus the
 * jsonbom tree that selects which response fields are populated. An empty list
 * matches nothing.</p>
 */
@Schema(description = "On-demand quest query")
public class QuestsQueryRequest {

    @Schema(description = "Quest ids to read; at most 200 entries, an empty list matches nothing")
    private List<String> questIds = new ArrayList<>();

    @Schema(description = "jsonbom field selection tree")
    private Bom bom;

    public QuestsQueryRequest() {
    }

    public List<String> getQuestIds() {
        return questIds;
    }

    public void setQuestIds(List<String> questIds) {
        List<String> copy = questIds == null ? List.of() : new ArrayList<>(questIds);
        if (copy.size() > GuildProtocol.MAX_BATCH_STATUS) {
            throw new IllegalArgumentException(
                    "at most " + GuildProtocol.MAX_BATCH_STATUS + " quest ids per query");
        }
        copy.forEach(GuildIds::requireQuestId);
        this.questIds = new ArrayList<>(copy);
    }

    public Bom getBom() {
        return bom;
    }

    public void setBom(Bom bom) {
        this.bom = bom;
    }
}
