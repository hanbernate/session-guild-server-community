package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.Bom;

import java.util.List;

/** Query for quests by id; ordering is preserved by the result. */
public record QuestQuery(List<String> questIds, Bom bom) {

    public QuestQuery {
        List<String> ids = questIds == null ? List.of() : List.copyOf(questIds);
        ids.forEach(GuildIds::requireQuestId);
        questIds = ids;
        bom = QuestBomDefaults.withControlFields(bom);
    }

    public QuestQuery(List<String> questIds) {
        this(questIds, null);
    }
}
