package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

import java.util.Map;

/**
 * The request BOM's default tree: every field the query result can expose.
 *
 * <p>{@link QuestQuery} normalises a null/empty BOM to this tree, so the
 * repository and orchestrator never branch on "no BOM".</p>
 */
public final class QuestBomDefaults {

    private QuestBomDefaults() {
    }

    /**
     * Merge the fields that are not user-selectable but are required by the
     * controller: identity plus missing-item markers. With them always present,
     * the selected result needs no post-mapping restoration.
     */
    public static Bom withControlFields(Bom bom) {
        if (bom == null || bom.isEmpty()) {
            return allFields();
        }
        BomOrValue child = bom.get("quests");
        if (child == null || child.bom() == null) {
            return allFields();
        }
        Bom copy = new Bom();
        for (Map.Entry<String, BomOrValue> entry : bom.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().clone());
        }
        Bom quests = copy.get("quests").bom();
        quests.putIfAbsent("questId", BomOrValue.EMPTY);
        quests.putIfAbsent("missing", BomOrValue.EMPTY);
        quests.putIfAbsent("code", BomOrValue.EMPTY);
        quests.putIfAbsent("error", BomOrValue.EMPTY);
        return copy;
    }

    public static Bom allFields() {
        Bom quests = new Bom();
        quests.put("questId", BomOrValue.EMPTY);
        quests.put("status", BomOrValue.EMPTY);
        quests.put("round", BomOrValue.EMPTY);
        quests.put("summary", BomOrValue.EMPTY);
        quests.put("outcome", BomOrValue.EMPTY);
        quests.put("artifacts", new BomOrValue(null, fields(
                "path", "description", "exists", "bytes", "isDirectory")));
        quests.put("files", new BomOrValue(null, fields("digest", "name", "bytes")));
        quests.put("title", BomOrValue.EMPTY);
        quests.put("group", BomOrValue.EMPTY);
        quests.put("access", new BomOrValue(null, fields("owner", "group", "other")));
        quests.put("checkedAt", BomOrValue.EMPTY);
        quests.put("missing", BomOrValue.EMPTY);
        quests.put("code", BomOrValue.EMPTY);
        quests.put("error", BomOrValue.EMPTY);

        Bom root = new Bom();
        root.put("quests", new BomOrValue(null, quests));
        return root;
    }

    private static Bom fields(String... names) {
        Bom bom = new Bom();
        for (String name : names) {
            bom.put(name, BomOrValue.EMPTY);
        }
        return bom;
    }
}
