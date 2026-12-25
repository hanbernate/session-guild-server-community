package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.support.BomJson;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

/**
 * The interface BOM's default tree: every field the query response can expose.
 *
 * <p>{@link CommissionQuery} normalises a null/empty BOM to this tree, so the
 * repository and orchestrator never branch on "no BOM". The orchestrator
 * transforms this interface BOM into the upstream BOM before the repository
 * sees it.</p>
 */
public final class CommissionBomDefaults {

    /**
     * Large BOMs are easier to read as JSON. This is the full interface
     * selection tree; it is parsed once and cloned by {@link #allFields()}.
     */
    private static final Bom ALL_FIELDS = BomJson.read("""
            {
              "commissions": {
                "commissionId": "",
                "status": "",
                "round": "",
                "summary": "",
                "outcome": "",
                "artifacts": {
                  "file": "",
                  "description": ""
                },
                "files": {
                  "digest": "",
                  "name": "",
                  "bytes": ""
                },
                "title": "",
                "group": "",
                "access": "",
                "checkedAt": "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "missing": "",
                "code": "",
                "error": ""
              }
            }
            """);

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
        return ALL_FIELDS.clone();
    }
}
