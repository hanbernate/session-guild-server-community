package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.adapter.out.persistence.entity.NodeRow;
import io.github.hanbernate.guild.server.domain.model.NewNode;
import io.github.hanbernate.guild.server.domain.model.NodeFlagsUpdate;
import io.github.hanbernate.guild.server.domain.model.NodeKeyRotation;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * JDBC implementation of the {@code guild_node} port.
 *
 * <p>Discovery reads are reactive and column-pruned by the upstream BOM against
 * the physical columns declared on {@link NodeRow}; writes are blocking so the
 * orchestrator can hold node and workspace writes in one JDBC transaction.</p>
 */
@Repository
public class JdbcNodeRepository extends AbstractBomDao<NodeRow> implements NodeRepository {

    private static final String AVAILABLE_WHERE =
            "n.enabled = true and n.role_worker = true "
                    + "and n.link_state in ('UNKNOWN', 'ONLINE')";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcNodeRepository(NamedParameterJdbcTemplate jdbc) {
        super(NodeRow.class);
        this.jdbc = jdbc;
    }

    @Override
    public Mono<List<NodeProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    ) {
        return Mono.zip(filter, selection)
                .map(values -> readAvailable(values.getT1(), values.getT2()));
    }

    @Override
    public Mono<List<NodeRecord>> findAll() {
        return Mono.fromSupplier(this::readAll);
    }

    /** Blocking read shared with the database-backed auth registry in this package. */
    List<NodeRecord> readAll() {
        List<NodeRow> rows = jdbc.query(
                "select " + selectList(null) + " from guild_node n order by n.node_id", rowMapper());
        Map<String, List<String>> groups = loadGroups(null);
        return rows.stream().map(row -> toRecord(row, groups)).toList();
    }

    @Override
    public Mono<NodeRecord> insert(Mono<NewNode> node, Mono<Instant> now) {
        return Mono.zip(node, now).map(values -> insertBlocking(values.getT1(), values.getT2()));
    }

    private NodeRecord insertBlocking(NewNode node, Instant now) {
        try {
            int updated = jdbc.getJdbcTemplate().update(
                    "insert into guild_node (node_id, display_name, description, public_key, "
                            + "key_fingerprint, role_origin, role_worker, enabled, link_state, "
                            + "created_at, updated_at) "
                            + "values (?, ?, '', ?, ?, true, true, true, 'UNKNOWN', ?, ?)",
                    node.id(), node.id(), node.publicKey(), node.fingerprint(),
                    Timestamp.from(now), Timestamp.from(now));
            if (updated != 1) {
                throw new GuildException(GuildErrorCode.SERVER,
                        "could not register node " + node.id());
            }
        } catch (DuplicateKeyException failure) {
            throw new GuildException(GuildErrorCode.CONFLICT,
                    "node " + node.id() + " or its public key is already registered", failure);
        }
        return new NodeRecord(node.id(), node.id(), "", node.publicKey(), node.fingerprint(),
                true, true, true, List.of(), null);
    }

    @Override
    public Mono<NodeRecord> updateProfile(
            Mono<String> nodeId,
            Mono<String> name,
            Mono<String> description,
            Mono<Instant> now
    ) {
        return Mono.zip(nodeId, name, description, now)
                .map(values -> updateProfileBlocking(
                        values.getT1(), values.getT2(), values.getT3(), values.getT4()));
    }

    private NodeRecord updateProfileBlocking(
            String nodeId, String name, String description, Instant now) {
        int updated = jdbc.getJdbcTemplate().update(
                "update guild_node set display_name = ?, description = ?, "
                        + "profile_updated_at = ?, updated_at = ? where node_id = ?",
                name, description, Timestamp.from(now), Timestamp.from(now), nodeId);
        requireUpdated(updated, nodeId);
        return findRecord(nodeId);
    }

    @Override
    public Mono<NodeRecord> replacePublicKey(Mono<NodeKeyRotation> rotation, Mono<Instant> now) {
        return Mono.zip(rotation, now)
                .map(values -> replacePublicKeyBlocking(values.getT1(), values.getT2()));
    }

    private NodeRecord replacePublicKeyBlocking(NodeKeyRotation rotation, Instant now) {
        try {
            int updated = jdbc.getJdbcTemplate().update(
                    "update guild_node set public_key = ?, key_fingerprint = ?, updated_at = ? "
                            + "where node_id = ?",
                    rotation.publicKey(), rotation.fingerprint(), Timestamp.from(now),
                    rotation.nodeId());
            requireUpdated(updated, rotation.nodeId());
        } catch (DuplicateKeyException failure) {
            throw new GuildException(GuildErrorCode.CONFLICT,
                    "public key is already registered to another node", failure);
        }
        return findRecord(rotation.nodeId());
    }

    @Override
    public Mono<NodeRecord> updateFlags(Mono<NodeFlagsUpdate> update, Mono<Instant> now) {
        return Mono.zip(update, now)
                .map(values -> updateFlagsBlocking(values.getT1(), values.getT2()));
    }

    private NodeRecord updateFlagsBlocking(NodeFlagsUpdate update, Instant now) {
        List<String> assignments = new ArrayList<>();
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("updatedAt", Timestamp.from(now))
                .addValue("nodeId", update.nodeId());
        if (update.enabled() != null) {
            assignments.add("enabled = :enabled");
            parameters.addValue("enabled", update.enabled());
        }
        if (update.origin() != null) {
            assignments.add("role_origin = :origin");
            parameters.addValue("origin", update.origin());
        }
        if (update.worker() != null) {
            assignments.add("role_worker = :worker");
            parameters.addValue("worker", update.worker());
        }
        assignments.add("updated_at = :updatedAt");
        int updated = jdbc.update(
                "update guild_node set " + String.join(", ", assignments)
                        + " where node_id = :nodeId", parameters);
        requireUpdated(updated, update.nodeId());
        return findRecord(update.nodeId());
    }

    private List<NodeProjection> readAvailable(NodeQueryFilter filter, Bom selection) {
        Bom nodesBom = nodesBom(selection);
        // Empty BOM selects nothing: short-circuit before any SQL.
        if (nodesBom != null && nodesBom.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("select ")
                .append(nodeSelectList(nodesBom))
                .append(" from guild_node n where ").append(AVAILABLE_WHERE);
        if (filter != null && filter.nodeId() != null) {
            sql.append(" and n.node_id = :nodeId");
            parameters.addValue("nodeId", filter.nodeId());
        }
        sql.append(" order by n.node_id");
        List<NodeRow> rows = jdbc.query(sql.toString(), parameters, rowMapper());
        if (rows.isEmpty()) {
            return List.of();
        }
        boolean needGroups = (nodesBom != null && nodesBom.containsKey("groups"))
                || (filter != null && filter.groupId() != null);
        Map<String, List<String>> groups = needGroups
                ? loadGroups(rows.stream().map(NodeRow::getId).toList())
                : Map.of();
        return rows.stream()
                .map(row -> new NodeProjection(
                        row.getId(), row.getName(), row.getDescription(),
                        groups.getOrDefault(row.getId(), List.of())))
                .toList();
    }

    private String nodeSelectList(Bom nodesBom) {
        Set<String> columns = new LinkedHashSet<>();
        if (nodesBom == null) {
            columns.addAll(bomKeys());
        } else {
            for (String key : nodesBom.keySet()) {
                String column = columnFor(key);
                if (column != null) {
                    columns.add(column);
                }
            }
        }
        columns.add("node_id");
        return columns.stream().map(column -> "n." + column).collect(Collectors.joining(", "));
    }

    private NodeRecord findRecord(String nodeId) {
        NodeRow row = jdbc.query(
                "select " + selectList(null) + " from guild_node n where n.node_id = :nodeId",
                new MapSqlParameterSource("nodeId", nodeId),
                rowMapper()).stream().findFirst().orElseThrow(() ->
                new GuildException(GuildErrorCode.NOT_FOUND,
                        "node " + nodeId + " is not registered"));
        return toRecord(row, loadGroups(List.of(nodeId)));
    }

    private Map<String, List<String>> loadGroups(List<String> nodeIds) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        String sql = "select node_id, group_id from guild_group_member";
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        if (nodeIds != null) {
            if (nodeIds.isEmpty()) {
                return groups;
            }
            sql += " where node_id in (:nodeIds)";
            parameters.addValue("nodeIds", nodeIds);
        }
        jdbc.query(sql + " order by node_id, group_id", parameters, resultSet -> {
            groups.computeIfAbsent(resultSet.getString("node_id"),
                            ignored -> new ArrayList<>())
                    .add(resultSet.getString("group_id"));
        });
        return groups;
    }

    private static Bom nodesBom(Bom root) {
        if (root == null) {
            return null;
        }
        BomOrValue nodes = root.get("nodes");
        return nodes == null ? null : nodes.bom();
    }

    private static void requireUpdated(int updated, String nodeId) {
        if (updated == 0) {
            throw new GuildException(GuildErrorCode.NOT_FOUND,
                    "node " + nodeId + " is not registered");
        }
    }

    private static NodeRecord toRecord(NodeRow row, Map<String, List<String>> groups) {
        Timestamp updated = row.getProfileUpdatedAt();
        return new NodeRecord(
                row.getId(),
                row.getName(),
                row.getDescription(),
                row.getPublicKey(),
                row.getPublicKeyFingerprint(),
                Boolean.TRUE.equals(row.getEnabled()),
                Boolean.TRUE.equals(row.getOrigin()),
                Boolean.TRUE.equals(row.getWorker()),
                groups.getOrDefault(row.getId(), List.of()),
                updated == null ? null : updated.toInstant()
        );
    }
}
