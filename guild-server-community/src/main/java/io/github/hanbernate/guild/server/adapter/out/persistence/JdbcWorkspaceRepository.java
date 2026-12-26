package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.WorkspaceRow;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * JDBC implementation of the {@code guild_workspace} port.
 *
 * <p>The discovery read is reactive and column-pruned by the upstream BOM
 * against {@link WorkspaceRow}'s physical columns; {@code replaceSnapshot}
 * participates in the orchestrator's JDBC transaction.</p>
 */
@Repository
public class JdbcWorkspaceRepository extends AbstractBomDao<WorkspaceRow>
        implements WorkspaceRepository {

    private static final String AVAILABLE_WHERE =
            "n.enabled = true and n.role_worker = true "
                    + "and n.link_state in ('UNKNOWN', 'ONLINE')";

    private static final String INSERT_SQL =
            "insert into guild_workspace (node_id, remote_id, title, description, "
                    + "description_updated_at, reported_at) values (?, ?, ?, ?, ?, ?)";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcWorkspaceRepository(NamedParameterJdbcTemplate jdbc) {
        super(WorkspaceRow.class);
        this.jdbc = jdbc;
    }

    @Override
    public Mono<List<WorkspaceProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    ) {
        return Mono.zip(filter, selection)
                .map(values -> readAvailable(values.getT1(), values.getT2()));
    }

    @Override
    public Map<String, List<NodeWorkspace>> findByNodeIds(Collection<String> nodeIds) {
        Map<String, List<NodeWorkspace>> byNode = new LinkedHashMap<>();
        if (nodeIds == null || nodeIds.isEmpty()) {
            return byNode;
        }
        String sql = "select node_id, remote_id, title, description, description_updated_at "
                + "from guild_workspace where node_id in (:nodeIds) "
                + "order by node_id, title, remote_id";
        RowCallbackHandler handler = resultSet -> addWorkspace(byNode, resultSet);
        jdbc.query(sql, new MapSqlParameterSource("nodeIds", nodeIds), handler);
        return byNode;
    }

    @Override
    public void replaceSnapshot(String nodeId, List<NodeWorkspace> workspaces, Instant now) {
        jdbc.getJdbcTemplate().update("delete from guild_workspace where node_id = ?", nodeId);
        if (workspaces == null || workspaces.isEmpty()) {
            return;
        }
        Timestamp reportedAt = Timestamp.from(now);
        jdbc.getJdbcTemplate().batchUpdate(INSERT_SQL, workspaces, workspaces.size(),
                (statement, workspace) -> bindWorkspace(statement, nodeId, workspace, reportedAt));
    }

    private List<WorkspaceProjection> readAvailable(NodeQueryFilter filter, Bom selection) {
        Bom workspacesBom = workspacesBom(selection);
        // Workspace read is required only when the BOM selects workspace fields.
        if (workspacesBom == null || workspacesBom.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("select ")
                .append(workspaceSelectList(workspacesBom))
                .append(" from guild_workspace w join guild_node n on n.id = w.node_id")
                .append(" where ").append(AVAILABLE_WHERE);
        if (filter != null && filter.nodeId() != null) {
            sql.append(" and n.id = :nodeId");
            parameters.addValue("nodeId", filter.nodeId());
        }
        sql.append(" order by w.node_id, w.title, w.remote_id");
        return jdbc.query(sql.toString(), parameters, rowMapper()).stream()
                .map(this::toProjection)
                .toList();
    }

    private String workspaceSelectList(Bom workspacesBom) {
        Set<String> columns = new LinkedHashSet<>();
        for (String key : workspacesBom.keySet()) {
            String column = columnFor(key);
            if (column != null) {
                columns.add(column);
            }
        }
        columns.add("node_id");
        columns.add("remote_id");
        return columns.stream().map(column -> "w." + column).collect(Collectors.joining(", "));
    }

    private WorkspaceProjection toProjection(WorkspaceRow row) {
        Timestamp updated = row.getDescriptionUpdatedAt();
        return new WorkspaceProjection(
                row.getNodeId(),
                row.getId(),
                row.getTitle(),
                row.getDescription(),
                updated == null ? null : updated.toInstant().toString()
        );
    }

    private static Bom workspacesBom(Bom root) {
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

    private static void addWorkspace(
            Map<String, List<NodeWorkspace>> byNode, ResultSet resultSet) throws SQLException {
        Timestamp updated = resultSet.getTimestamp("description_updated_at");
        byNode.computeIfAbsent(resultSet.getString("node_id"), ignored -> new ArrayList<>())
                .add(new NodeWorkspace(
                        resultSet.getString("remote_id"),
                        resultSet.getString("title"),
                        resultSet.getString("description"),
                        updated == null ? null : updated.toInstant()));
    }

    private static void bindWorkspace(
            PreparedStatement statement, String nodeId, NodeWorkspace workspace,
            Timestamp reportedAt) throws SQLException {
        statement.setString(1, nodeId);
        statement.setString(2, workspace.workspaceId());
        statement.setString(3, workspace.title());
        statement.setString(4, workspace.description());
        statement.setTimestamp(5, workspace.descriptionUpdatedAt() == null
                ? null : Timestamp.from(workspace.descriptionUpdatedAt()));
        statement.setTimestamp(6, reportedAt);
    }
}
