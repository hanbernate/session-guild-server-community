package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.application.orchestrator.QuestBomDefaults;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The BOM must prune the SQL column list, not just the response: a field the
 * caller did not request must never appear in the SELECT.
 */
class QuestBomDaoTest {

    private final JdbcQuestQueryRepository dao =
            new JdbcQuestQueryRepository(null, null);

    @Test
    void requestedKeysBecomeOnlyThoseColumns() {
        Bom quests = new Bom();
        quests.put("questId", BomOrValue.EMPTY);
        quests.put("summary", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("quests", new BomOrValue(null, quests));

        Bom selection = QuestBomDao.questBom(root);
        String columns = dao.questSelectList(selection);

        assertTrue(columns.contains("q.quest_id"), columns);
        assertTrue(columns.contains("r.summary"), columns);
        assertTrue(columns.contains("q.round_no"), columns);
        assertFalse(columns.contains("r.artifacts_json"), columns);
        assertFalse(columns.contains("q.access_mode"), columns);
        assertFalse(columns.contains("q.title"), columns);
    }

    @Test
    void defaultBomUsesEveryMappedColumn() {
        String columns = dao.questSelectList(
                QuestBomDao.questBom(QuestBomDefaults.allFields()));

        assertTrue(columns.contains("q.status"), columns);
        assertTrue(columns.contains("q.title"), columns);
        assertTrue(columns.contains("q.group_id"), columns);
        assertTrue(columns.contains("q.access_mode"), columns);
        assertTrue(columns.contains("r.summary"), columns);
        assertTrue(columns.contains("r.outcome"), columns);
        assertTrue(columns.contains("r.artifacts_json"), columns);
        assertTrue(columns.contains("r.files_json"), columns);
    }

    @Test
    void missingItemKeysDoNotBreakTheSelect() {
        Bom quests = new Bom();
        quests.put("checkedAt", BomOrValue.EMPTY);
        quests.put("code", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("quests", new BomOrValue(null, quests));

        String columns = dao.questSelectList(QuestBomDao.questBom(root));

        assertTrue(columns.contains("q.quest_id"), columns);
        assertTrue(columns.contains("q.round_no"), columns);
        assertFalse(Arrays.stream(columns.split(","))
                .anyMatch(column -> column.contains("null")), columns);
    }
}
