package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.QuestRow;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Quest-specific BOM → SQL selection.
 *
 * <p>The query joins {@code guild_quest} (q) and {@code guild_quest_round} (r).
 * Requested BOM keys become qualified columns; unrequested columns are never
 * read. {@code quest_id} and {@code round_no} are always selected because the
 * join and the result ordering need them.</p>
 */
public abstract class QuestBomDao extends AbstractBomDao<QuestRow> {

    protected QuestBomDao() {
        super(QuestRow.class);
    }

    private static final Set<String> ROUND_COLUMNS =
            Set.of("summary", "outcome", "artifacts_json", "files_json");

    /** The child BOM under {@code quests}, or a flat BOM as a fallback. */
    protected static Bom questBom(Bom root) {
        if (root == null) {
            return null;
        }
        if (!root.containsKey("quests")) {
            return root;
        }
        BomOrValue child = root.get("quests");
        return child == null ? null : child.bom();
    }

    protected String questSelectList(Bom questBom) {
        Set<String> columns = new LinkedHashSet<>();
        for (String key : questBom.keySet()) {
            String column = columnFor(key);
            if (column != null) {
                columns.add(qualified(column));
            }
        }
        // Join key and current-round marker; the assembler needs both.
        columns.add("q.quest_id");
        columns.add("q.round_no");
        return String.join(",", columns);
    }

    protected String questFromSql() {
        return "guild_quest q left join guild_quest_round r "
                + "on r.quest_id = q.quest_id and r.round_no = q.round_no";
    }

    private static String qualified(String column) {
        return ROUND_COLUMNS.contains(column) ? "r." + column : "q." + column;
    }
}
