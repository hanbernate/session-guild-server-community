package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Query for {@code POST /quests}.
 *
 * <p>Replaces the old batch status endpoint. Filters are ordinary fields;
 * {@code bom} selects which response fields are populated.</p>
 */
@Schema(description = "On-demand quest query")
public class QuestsQueryRequest {

    @Schema(description = "Optional quest id filter; at most 200 entries")
    private List<String> questIds = new ArrayList<>();

    @Schema(description = "Optional status filter", allowableValues = {"in_progress", "completed", "declined"})
    private String status;

    @Schema(description = "Optional workspace routing key filter")
    private String workspace;

    @Schema(description = "Optional round filter")
    private Integer round;

    @Schema(description = "Maximum number of quests to return", example = "100")
    private Integer limit = 100;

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (status != null && !status.isBlank()) {
            QuestStatus.fromWire(status);
            this.status = status;
        } else {
            this.status = null;
        }
    }

    public String getWorkspace() {
        return workspace;
    }

    public void setWorkspace(String workspace) {
        this.workspace = GuildIds.blankToNull(workspace);
    }

    public Integer getRound() {
        return round;
    }

    public void setRound(Integer round) {
        if (round != null && round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        this.round = round;
    }

    public Integer getLimit() {
        return limit;
    }

    public void setLimit(Integer limit) {
        if (limit == null) {
            this.limit = 100;
            return;
        }
        if (limit < 1 || limit > GuildProtocol.MAX_BATCH_STATUS) {
            throw new IllegalArgumentException("limit must be between 1 and " + GuildProtocol.MAX_BATCH_STATUS);
        }
        this.limit = limit;
    }

    public Bom getBom() {
        return bom;
    }

    public void setBom(Bom bom) {
        this.bom = bom;
    }
}
