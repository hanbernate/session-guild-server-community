package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.adapter.out.persistence.entity.WorkspaceRow;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC implementation of the {@code guild_workspace} port.
 *
 * <p>The discovery read is reactive and column-pruned by the upstream BOM;
 * {@code replaceSnapshot} participates in the orchestrator's JDBC transaction.</p>
 */
@Repository
public class JdbcWorkspaceRepository extends WorkspaceBomDao implements WorkspaceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcWorkspaceRepository(NamedParameterJdbcTemplate jdbc) {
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
        jdbc.query(sql, new MapSqlParameterSource("nodeIds", nodeIds), resultSet -> {
            Timestamp updated = resultSet.getTimestamp("description_updated_at");
            byNode.computeIfAbsent(resultSet.getString("node_id"),
                            ignored -> new ArrayList<>())
                    .add(new NodeWorkspace(
                            resultSet.getString("remote_id"),
                            resultSet.getString("title"),
                            resultSet.getString("description"),
                            updated == null ? null : updated.toInstant()));
        });
        return byNode;
    }

    @Override
    public void replaceSnapshot(String nodeId, List<NodeWorkspace> workspaces, Instant now) {
        jdbc.getJdbcTemplate().update("delete from guild_workspace where node_id = ?", nodeId);
        if (workspaces == null || workspaces.isEmpty()) {
            return;
        }
        Timestamp reportedAt = Timestamp.from(now);
        jdbc.getJdbcTemplate().batchUpdate(
                "insert into guild_workspace (node_id, remote_id, title, description, "
                        + "description_updated_at, reported_at) values (?, ?, ?, ?, ?, ?)",
                workspaces, workspaces.size(), (statement, workspace) -> {
                    statement.setString(1, nodeId);
                    statement.setString(2, workspace.workspaceId());
                    statement.setString(3, workspace.title());
                    statement.setString(4, workspace.description());
                    statement.setTimestamp(5, workspace.descriptionUpdatedAt() == null
                            ? null : Timestamp.from(workspace.descriptionUpdatedAt()));
                    statement.setTimestamp(6, reportedAt);
                });
    }

    private List<WorkspaceProjection> readAvailable(NodeQueryFilter filter, Bom selection) {
        Bom workspacesBom = workspacesBom(selection);
        if (workspacesBom == null) {
            return List.of();
        }
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("select ")
                .append(selectList(workspacesBom))
                .append(" from ").append(workspaceFromSql())
                .append(" where ").append(availableNodeWhereSql());
        if (filter != null && filter.nodeId() != null) {
            sql.append(" and n.id = :nodeId");
            parameters.addValue("nodeId", filter.nodeId());
        }
        sql.append(" order by w.node_id, w.title, w.remote_id");
        List<WorkspaceRow> rows = jdbc.query(sql.toString(), parameters, rowMapper());
        return rows.stream().map(this::toProjection).toList();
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
}
