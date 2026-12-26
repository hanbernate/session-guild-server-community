package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.WorkspaceRow;
import io.github.hanbernate.guild.server.application.service.DefaultWorkspaceSnapshotService;
import io.github.hanbernate.guild.server.application.service.WorkspaceSnapshotService;
import io.github.hanbernate.guild.server.application.service.WorkspaceSyncPlan;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.sql.PreparedStatement;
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
 * against {@link WorkspaceRow}'s physical columns; {@code applySnapshot}
 * applies an idempotent row-level diff without a cross-write transaction.</p>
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

    private static final String UPDATE_SQL =
            "update guild_workspace set title = ?, description = ?, "
                    + "description_updated_at = ?, reported_at = ? "
                    + "where node_id = ? and remote_id = ?";

    private static final String DELETE_SQL =
            "delete from guild_workspace where node_id = ? and remote_id = ?";

    private static final String CURRENT_SQL =
            "select remote_id, title, description, description_updated_at "
                    + "from guild_workspace where node_id = ? order by remote_id";

    private final NamedParameterJdbcTemplate jdbc;
    private final WorkspaceSnapshotService snapshotService = new DefaultWorkspaceSnapshotService();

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
    public Mono<Map<String, List<NodeWorkspace>>> findByNodeIds(
            Mono<Collection<String>> nodeIds,
            Mono<Bom> selection
    ) {
        return Mono.zip(nodeIds, selection)
                .map(values -> readByNodeIds(values.getT1(), values.getT2()));
    }

    @Override
    public Mono<Void> applySnapshot(
            Mono<String> nodeId,
            Mono<List<NodeWorkspace>> snapshot,
            Mono<Instant> now
    ) {
        return Mono.zip(nodeId, snapshot, now)
                .map(values -> {
                    applySnapshotBlocking(values.getT1(), values.getT2(), values.getT3());
                    return values.getT1();
                })
                .then();
    }

    private void applySnapshotBlocking(
            String nodeId, List<NodeWorkspace> snapshot, Instant now) {
        WorkspaceSyncPlan plan = snapshotService.plan(currentWorkspaces(nodeId), snapshot);
        Timestamp reportedAt = Timestamp.from(now);
        deleteWorkspaces(nodeId, plan.deleteIds());
        updateWorkspaces(nodeId, plan.updates(), reportedAt);
        insertWorkspaces(nodeId, plan.inserts(), reportedAt);
    }

    private List<NodeWorkspace> currentWorkspaces(String nodeId) {
        return jdbc.getJdbcTemplate().query(CURRENT_SQL, rowMapper(), nodeId).stream()
                .map(JdbcWorkspaceRepository::toNodeWorkspace)
                .toList();
    }

    private void deleteWorkspaces(String nodeId, List<String> deleteIds) {
        if (deleteIds.isEmpty()) {
            return;
        }
        jdbc.getJdbcTemplate().batchUpdate(DELETE_SQL, deleteIds, deleteIds.size(),
                (statement, id) -> {
                    statement.setString(1, nodeId);
                    statement.setString(2, id);
                });
    }

    private void updateWorkspaces(
            String nodeId, List<NodeWorkspace> updates, Timestamp reportedAt) {
        if (updates.isEmpty()) {
            return;
        }
        BatchPreparedStatementSetter setter = new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement statement, int index) throws SQLException {
                bindUpdate(statement, nodeId, updates.get(index), reportedAt);
            }

            @Override
            public int getBatchSize() {
                return updates.size();
            }
        };
        jdbc.getJdbcTemplate().batchUpdate(UPDATE_SQL, setter);
    }

    private void insertWorkspaces(
            String nodeId, List<NodeWorkspace> inserts, Timestamp reportedAt) {
        if (inserts.isEmpty()) {
            return;
        }
        jdbc.getJdbcTemplate().batchUpdate(INSERT_SQL, inserts, inserts.size(),
                (statement, workspace) -> bindWorkspace(statement, nodeId, workspace, reportedAt));
    }

    private static void bindUpdate(
            PreparedStatement statement, String nodeId, NodeWorkspace workspace,
            Timestamp reportedAt) throws SQLException {
        statement.setString(1, workspace.title());
        statement.setString(2, workspace.description());
        statement.setTimestamp(3, workspace.descriptionUpdatedAt() == null
                ? null : Timestamp.from(workspace.descriptionUpdatedAt()));
        statement.setTimestamp(4, reportedAt);
        statement.setString(5, nodeId);
        statement.setString(6, workspace.workspaceId());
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

    private Map<String, List<NodeWorkspace>> readByNodeIds(
            Collection<String> nodeIds, Bom selection) {
        Bom workspacesBom = workspacesBom(selection);
        // Empty selection or unselected workspaces subtree: short-circuit without SQL.
        if (nodeIds == null || nodeIds.isEmpty()
                || workspacesBom == null || workspacesBom.isEmpty()) {
            return Map.of();
        }
        String sql = "select " + workspaceSelectList(workspacesBom)
                + " from guild_workspace w where w.node_id in (:nodeIds) "
                + "order by w.node_id, w.title, w.remote_id";
        Map<String, List<NodeWorkspace>> byNode = new LinkedHashMap<>();
        for (WorkspaceRow row : jdbc.query(sql,
                new MapSqlParameterSource("nodeIds", nodeIds), rowMapper())) {
            byNode.computeIfAbsent(row.getNodeId(), ignored -> new ArrayList<>())
                    .add(toNodeWorkspace(row));
        }
        return byNode;
    }

    private static NodeWorkspace toNodeWorkspace(WorkspaceRow row) {
        Timestamp updated = row.getDescriptionUpdatedAt();
        return new NodeWorkspace(
                row.getId(), row.getTitle(), row.getDescription(),
                updated == null ? null : updated.toInstant());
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
