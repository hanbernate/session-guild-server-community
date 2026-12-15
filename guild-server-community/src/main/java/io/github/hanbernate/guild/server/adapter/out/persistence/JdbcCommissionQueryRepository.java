package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.server.adapter.out.persistence.entity.CommissionRow;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.CommissionProjection;
import io.github.hanbernate.guild.server.domain.port.out.CommissionQueryRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * JDBC read side. The BOM drives both the SELECT column list and the row
 * mapping: only requested columns are read, and unrequested fields stay null.
 */
@Repository
public class JdbcCommissionQueryRepository extends CommissionBomDao implements CommissionQueryRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper jsonMapper;

    public JdbcCommissionQueryRepository(NamedParameterJdbcTemplate jdbc, JsonMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Mono<List<CommissionProjection>> findByOriginAndCommissionIds(
            Mono<String> originNodeId,
            Mono<List<String>> commissionIds,
            Mono<Bom> bom
    ) {
        return Mono.zip(originNodeId, commissionIds, bom)
                .map(values -> read(values.getT1(), values.getT2(), values.getT3()));
    }

    private List<CommissionProjection> read(String originNodeId, List<String> commissionIds, Bom bom) {
        if (commissionIds == null || commissionIds.isEmpty()) {
            return List.of();
        }
        String sql = "select " + commissionSelectList(commissionBom(bom))
                + " from " + commissionFromSql()
                + " where q.origin_node_id = :origin and q.commission_id in (:ids)";

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("origin", originNodeId)
                .addValue("ids", commissionIds);

        List<CommissionRow> rows = jdbc.query(sql, parameters, rowMapper());
        return rows.stream().map(this::toProjection).toList();
    }

    private CommissionProjection toProjection(CommissionRow row) {
        return new CommissionProjection(
                row.getCommissionId(),
                statusOf(row.getStatus()),
                row.getRoundNo() == null ? 1 : row.getRoundNo(),
                row.getSummary(),
                CommissionOutcome.fromWireOrNull(row.getOutcome()),
                artifacts(row.getArtifactsJson()),
                files(row.getFilesJson()),
                row.getTitle(),
                row.getGroupId(),
                row.getAccessMode()
        );
    }

    private static CommissionStatus statusOf(String stored) {
        if (stored == null) {
            return null;
        }
        return switch (stored) {
            case "COMPLETED" -> CommissionStatus.COMPLETED;
            case "DECLINED" -> CommissionStatus.DECLINED;
            default -> CommissionStatus.IN_PROGRESS;
        };
    }

    private List<FileRef> files(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = jsonMapper.readTree(json);
            if (root == null || !root.isArray()) {
                return List.of();
            }
            List<FileRef> files = new ArrayList<>();
            for (JsonNode item : root) {
                String digest = item.path("digest").asString("");
                String name = item.path("name").asString("");
                if (digest.isBlank() || name.isBlank()) {
                    continue;
                }
                files.add(new FileRef(digest, name, item.path("bytes").asLong(0L)));
            }
            return files;
        } catch (RuntimeException failure) {
            return List.of();
        }
    }

    private List<ArtifactRef> artifacts(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = jsonMapper.readTree(json);
            if (root == null || !root.isArray()) {
                return List.of();
            }
            List<ArtifactRef> artifacts = new ArrayList<>();
            for (JsonNode item : root) {
                String path = item.path("path").asString("");
                if (path.isBlank()) {
                    continue;
                }
                artifacts.add(new ArtifactRef(
                        path,
                        item.has("description") ? item.path("description").asString("") : null,
                        item.has("exists") ? item.path("exists").asBoolean() : null,
                        item.has("bytes") ? item.path("bytes").asLong() : null,
                        item.has("isDirectory") ? item.path("isDirectory").asBoolean() : null));
            }
            return artifacts;
        } catch (RuntimeException failure) {
            return List.of();
        }
    }
}
