package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.NodeRow;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * BOM → {@code guild_node} SELECT expressions.
 *
 * <p>The upstream BOM's {@code nodes} subtree drives the column list. Group
 * memberships live in {@code guild_group_member} and are read by the repository
 * only when the BOM selects {@code groups} or the filter requests a group.</p>
 */
public abstract class NodeBomDao extends AbstractBomDao<NodeRow> {

    private static final Map<String, String> EXPRESSIONS = Map.ofEntries(
            Map.entry("id", "n.id"),
            Map.entry("name", "n.display_name as name"),
            Map.entry("description", "n.description"),
            Map.entry("enabled", "n.enabled"),
            Map.entry("origin", "n.role_origin as origin"),
            Map.entry("worker", "n.role_worker as worker"),
            Map.entry("available",
                    "(case when n.enabled and n.role_worker and n.link_state = 'ONLINE' "
                            + "then true else false end) as available"),
            Map.entry("reported", "(n.profile_updated_at is not null) as reported"),
            Map.entry("publicKeyFingerprint", "n.key_fingerprint as public_key_fingerprint"),
            Map.entry("profileUpdatedAt", "n.profile_updated_at as profile_updated_at")
    );

    protected NodeBomDao() {
        super(NodeRow.class);
    }

    /** The {@code nodes} subtree of the upstream BOM; null means no field constraints. */
    protected static Bom nodesBom(Bom root) {
        if (root == null) {
            return null;
        }
        BomOrValue child = root.get("nodes");
        return child == null ? null : child.bom();
    }

    /** Only requested node columns are read; {@code n.id} is always included for nesting. */
    @Override
    protected String selectList(Bom nodeBom) {
        Set<String> columns = new LinkedHashSet<>();
        if (nodeBom == null || nodeBom.isEmpty()) {
            columns.addAll(EXPRESSIONS.values());
        } else {
            for (String key : nodeBom.keySet()) {
                String expression = EXPRESSIONS.get(key);
                if (expression != null) {
                    columns.add(expression);
                }
            }
        }
        columns.add("n.id");
        return String.join(", ", columns);
    }

    protected String nodeFromSql() {
        return "guild_node n";
    }

    /** Visibility predicate shared by node and workspace discovery reads. */
    protected String availableNodeWhereSql() {
        return "n.enabled = true and n.role_worker = true and n.link_state = 'ONLINE'";
    }
}
