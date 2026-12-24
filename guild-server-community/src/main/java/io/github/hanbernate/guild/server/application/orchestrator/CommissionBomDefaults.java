package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

/**
 * The request BOM's default tree: every field the query result can expose.
 *
 * <p>{@link CommissionQuery} normalises a null/empty BOM to this tree, so the
 * repository and orchestrator never branch on "no BOM".</p>
 */
public final class CommissionBomDefaults {

    private CommissionBomDefaults() {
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
        BomOrValue child = bom.get("commissions");
        if (child == null || child.bom() == null) {
            return allFields();
        }
        Bom copy = bom.clone();
        Bom commissions = copy.get("commissions").bom();
        // Control fields are not user-selectable. Force them to leaf markers so a
        // client cannot replace one with a nested BOM and change response semantics.
        commissions.put("commissionId", BomOrValue.EMPTY);
        commissions.put("missing", BomOrValue.EMPTY);
        commissions.put("code", BomOrValue.EMPTY);
        commissions.put("error", BomOrValue.EMPTY);
        return copy;
    }

    public static Bom allFields() {
        Bom commissions = new Bom();
        commissions.put("commissionId", BomOrValue.EMPTY);
        commissions.put("status", BomOrValue.EMPTY);
        commissions.put("round", BomOrValue.EMPTY);
        commissions.put("summary", BomOrValue.EMPTY);
        commissions.put("outcome", BomOrValue.EMPTY);
        commissions.put("artifacts", new BomOrValue(null, fields(
                "file", "description")));
        commissions.put("files", new BomOrValue(null, fields("digest", "name", "bytes")));
        commissions.put("title", BomOrValue.EMPTY);
        commissions.put("group", BomOrValue.EMPTY);
        commissions.put("access", new BomOrValue(null, fields("owner", "group", "other")));
        commissions.put("checkedAt", BomOrValue.EMPTY);
        commissions.put("missing", BomOrValue.EMPTY);
        commissions.put("code", BomOrValue.EMPTY);
        commissions.put("error", BomOrValue.EMPTY);

        Bom root = new Bom();
        root.put("commissions", new BomOrValue(null, commissions));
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
