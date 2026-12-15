package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.CommissionRow;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Commission-specific BOM → SQL selection.
 *
 * <p>The query joins {@code guild_commission} (q) and {@code guild_commission_round} (r).
 * Requested BOM keys become qualified columns; unrequested columns are never
 * read. {@code commission_id} and {@code round_no} are always selected because the
 * join and the result ordering need them.</p>
 */
public abstract class CommissionBomDao extends AbstractBomDao<CommissionRow> {

    protected CommissionBomDao() {
        super(CommissionRow.class);
    }

    private static final Set<String> ROUND_COLUMNS =
            Set.of("summary", "outcome", "artifacts_json", "files_json");

    /** The child BOM under {@code commissions}, or a flat BOM as a fallback. */
    protected static Bom commissionBom(Bom root) {
        if (root == null) {
            return null;
        }
        if (!root.containsKey("commissions")) {
            return root;
        }
        BomOrValue child = root.get("commissions");
        return child == null ? null : child.bom();
    }

    protected String commissionSelectList(Bom commissionBom) {
        Set<String> columns = new LinkedHashSet<>();
        for (String key : commissionBom.keySet()) {
            String column = columnFor(key);
            if (column != null) {
                columns.add(qualified(column));
            }
        }
        // Join key and current-round marker; the assembler needs both.
        columns.add("q.commission_id");
        columns.add("q.round_no");
        return String.join(",", columns);
    }

    protected String commissionFromSql() {
        return "guild_commission q left join guild_commission_round r "
                + "on r.commission_id = q.commission_id and r.round_no = q.round_no";
    }

    private static String qualified(String column) {
        return ROUND_COLUMNS.contains(column) ? "r." + column : "q." + column;
    }
}
