package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a quest query.
 *
 * <p>This is an application read model, not a web DTO. It is a JavaBean (no-arg
 * constructor + getters/setters) because jsonbom instantiates the target type
 * and writes only the selected fields; the orchestrator applies the
 * {@code Bom} before returning.</p>
 */
public class QuestQueryResult {

    @BomMapping("quests")
    private List<QuestView> quests = new ArrayList<>();

    public QuestQueryResult() {
    }

    public QuestQueryResult(List<QuestView> quests) {
        setQuests(quests);
    }

    public List<QuestView> getQuests() {
        return quests;
    }

    public void setQuests(List<QuestView> quests) {
        this.quests = quests == null ? new ArrayList<>() : new ArrayList<>(quests);
    }
}
