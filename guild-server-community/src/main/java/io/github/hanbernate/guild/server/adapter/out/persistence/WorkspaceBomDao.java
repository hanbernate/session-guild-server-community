package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.WorkspaceRow;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * BOM → {@code guild_workspace} SELECT expressions.
 *
 * <p>Only fields inside {@code nodes.workspaces} are read. The parent node id and
 * the workspace id are always present because the assembler nests rows under
 * their parent node.</p>
 */
public abstract class WorkspaceBomDao extends AbstractBomDao<WorkspaceRow> {

    private static final Map<String, String> EXPRESSIONS = Map.ofEntries(
            Map.entry("id", "w.remote_id as id"),
            Map.entry("title", "w.title"),
            Map.entry("description", "w.description"),
            Map.entry("descriptionUpdatedAt", "w.description_updated_at as description_updated_at")
    );

    protected WorkspaceBomDao() {
        super(WorkspaceRow.class);
    }

    /** The {@code nodes.workspaces} subtree of the upstream BOM; null when not selected. */
    protected static Bom workspacesBom(Bom root) {
        if (root == null) {
            return null;
        }
        BomOrValue nodes = root.get("nodes");
        if (nodes == null || nodes.bom() == null) {
            return null;
        }
        BomOrValue workspaces = nodes.bom().get("workspaces");
        return workspaces == null ? null : workspaces.bom();
    }

    @Override
    protected String selectList(Bom workspacesBom) {
        Set<String> columns = new LinkedHashSet<>();
        if (workspacesBom == null || workspacesBom.isEmpty()) {
            columns.addAll(EXPRESSIONS.values());
        } else {
            for (String key : workspacesBom.keySet()) {
                String expression = EXPRESSIONS.get(key);
                if (expression != null) {
                    columns.add(expression);
                }
            }
        }
        columns.add("w.node_id");
        columns.add("w.remote_id as id");
        return String.join(", ", columns);
    }

    protected String workspaceFromSql() {
        return "guild_workspace w join guild_node n on n.id = w.node_id";
    }

    /** Visibility predicate shared with node discovery. */
    protected String availableNodeWhereSql() {
        return "n.enabled = true and n.role_worker = true and n.link_state = 'ONLINE'";
    }
}
