package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /quests/status}.
 */
@Schema(description = "Batch quest reconciliation request")
public class BatchStatusRequest {

    @Schema(description = "Quests to query; at most 200 entries")
    private List<StatusQuery> quests = new ArrayList<>();

    public BatchStatusRequest() {
    }

    public List<StatusQuery> getQuests() {
        return quests;
    }

    public void setQuests(List<StatusQuery> quests) {
        List<StatusQuery> copy = quests == null ? List.of() : new ArrayList<>(quests);
        if (copy.size() > GuildProtocol.MAX_BATCH_STATUS) {
            throw new IllegalArgumentException(
                    "at most " + GuildProtocol.MAX_BATCH_STATUS + " quests per batch");
        }
        this.quests = new ArrayList<>(copy);
    }
}
