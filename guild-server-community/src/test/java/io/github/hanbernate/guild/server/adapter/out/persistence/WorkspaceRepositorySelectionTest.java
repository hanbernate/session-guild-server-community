package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.application.service.ServiceImplementations;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract of the workspace port: {@code findByNodeIds} is BOM-aware and
 * short-circuits an empty BOM or a selection without a
 * {@code nodes.workspaces} subtree to an empty map (no SQL), and returns the
 * grouped rows for exactly the requested nodes when the subtree is selected;
 * {@code applySnapshot} applies one authoritative snapshot as a row-level
 * diff whose writes are idempotent (unchanged rows keep their reported_at).
 * Runs on one shared H2 connection without starting Spring; the repository
 * implementation is discovered from the port, never by class name.
 */
class WorkspaceRepositorySelectionTest {

    private static DataSource dataSource;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void createSchema() {
        // One shared connection for schema and rows: H2 2.4.240 can raise a
        // false CHECK violation when the table is created on another
        // connection than the inserts.
        dataSource = new SingleConnectionDataSource(
                "jdbc:h2:mem:guild-workspace-selection;DB_CLOSE_DELAY=-1", "sa", "", true);
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(dataSource);
        jdbc = new JdbcTemplate(dataSource);
    }

    @AfterAll
    static void dropSchema() {
        if (dataSource instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // the in-memory database disappears with the JVM anyway
            }
        }
    }

    @BeforeEach
    void seed() {
        jdbc.update("delete from guild_workspace");
        jdbc.update("delete from guild_node");
        OffsetDateTime now = OffsetDateTime.parse("2026-12-20T00:00:00Z");
        for (String id : List.of("winbox", "other")) {
            jdbc.update("""
                    insert into guild_node
                        (node_id, display_name, public_key, key_fingerprint, role_origin, role_worker,
                         enabled, link_state, created_at, updated_at)
                    values (?, ?, ?, ?, true, true, true, 'ONLINE', ?, ?)
                    """,
                    id, id, "spki-" + id, "fp-" + id, now, now);
        }
        workspace("winbox", "abc", "Render pipeline", "video",
                OffsetDateTime.parse("2026-12-19T08:00:00Z"));
        workspace("winbox", "def", "Audio desk", "",
                OffsetDateTime.parse("2026-12-18T08:00:00Z"));
        workspace("other", "zzz", "Other desk", "other",
                OffsetDateTime.parse("2026-12-17T08:00:00Z"));
    }

    @Test
    void findByNodeIdsShortCircuitsWhenTheWorkspacesSubtreeIsNotSelected() {
        WorkspaceRepository repository = repository();
        List<String> nodeIds = List.of("winbox");

        // Rows exist in the table; the selection still short-circuits.
        Map<String, List<NodeWorkspace>> withoutSubtree = repository.findByNodeIds(
                Mono.just(nodeIds),
                Mono.just(bom("{\"nodes\":{\"id\":\"\",\"name\":\"\"}}"))).block();
        assertNotNull(withoutSubtree, "an unselected subtree answers an empty map");
        assertTrue(withoutSubtree.isEmpty(),
                "no nodes.workspaces subtree means no workspace SQL at all");

        Map<String, List<NodeWorkspace>> emptyBom = repository.findByNodeIds(
                Mono.just(nodeIds), Mono.just(new Bom())).block();
        assertNotNull(emptyBom, "an empty BOM answers an empty map");
        assertTrue(emptyBom.isEmpty(), "an empty BOM short-circuits as well");
    }

    @Test
    void findByNodeIdsReturnsGroupedRowsOnlyForTheRequestedNodes() {
        WorkspaceRepository repository = repository();
        Bom selection = bom("""
                {"nodes":{"workspaces":{
                  "id":"","title":"","description":"","descriptionUpdatedAt":""}}}
                """);

        Map<String, List<NodeWorkspace>> grouped = repository.findByNodeIds(
                Mono.just(List.of("winbox", "other")), Mono.just(selection)).block();

        assertNotNull(grouped);
        assertEquals(Set.of("winbox", "other"), grouped.keySet());
        assertEquals(Set.of("abc", "def"), ids(grouped.get("winbox")));
        assertEquals(List.of("zzz"), grouped.get("other").stream()
                .map(NodeWorkspace::workspaceId).toList());

        NodeWorkspace render = grouped.get("winbox").stream()
                .filter(workspace -> workspace.workspaceId().equals("abc"))
                .findFirst()
                .orElseThrow();
        assertEquals("Render pipeline", render.title());
        assertEquals("video", render.description());
        assertEquals(Instant.parse("2026-12-19T08:00:00Z"), render.descriptionUpdatedAt());

        // A narrower id list narrows the answer.
        Map<String, List<NodeWorkspace>> onlyOther = repository.findByNodeIds(
                Mono.just(List.of("other")), Mono.just(selection)).block();
        assertNotNull(onlyOther);
        assertEquals(Set.of("other"), onlyOther.keySet());
    }

    @Test
    void applySnapshotIsIdempotentAndLeavesUnchangedRowsUntouched() {
        WorkspaceRepository repository = repository();
        Instant seededReportedAt = Instant.parse("2026-12-20T00:00:00Z");
        Instant firstApply = Instant.parse("2026-12-26T10:00:00Z");
        Instant replay = Instant.parse("2026-12-26T11:00:00Z");

        // The seeded node holds abc (identical content) and def; the snapshot
        // keeps abc, adds ghi and drops def — full replacement at the logical
        // level, row-level diff underneath.
        List<NodeWorkspace> snapshot = List.of(
                new NodeWorkspace("abc", "Render pipeline", "video",
                        Instant.parse("2026-12-19T08:00:00Z")),
                new NodeWorkspace("ghi", "Grading desk", "color",
                        Instant.parse("2026-12-17T08:00:00Z")));

        repository.applySnapshot(
                Mono.just("winbox"), Mono.just(snapshot), Mono.just(firstApply)).block();

        Map<String, Instant> afterFirst = reportedAtByRemoteId();
        assertEquals(Set.of("abc", "ghi"), afterFirst.keySet(),
                "the unchanged row stays, the new row is added, the missing row is gone");
        assertEquals(seededReportedAt, afterFirst.get("abc"),
                "an unchanged row keeps its reported_at");
        assertEquals(firstApply, afterFirst.get("ghi"),
                "an inserted row is stamped with the write instant");

        // Stored rows carry their internal primary key (never exported on the
        // wire), and updates run on the natural key so the id stays stable.
        Map<String, Long> idsAfterFirst = workspaceIds(repository);
        assertTrue(idsAfterFirst.get("abc") > 0, String.valueOf(idsAfterFirst));
        assertTrue(idsAfterFirst.get("ghi") > 0, String.valueOf(idsAfterFirst));

        // Replaying the same snapshot converges: nothing is re-stamped.
        repository.applySnapshot(
                Mono.just("winbox"), Mono.just(snapshot), Mono.just(replay)).block();

        Map<String, Instant> afterReplay = reportedAtByRemoteId();
        assertEquals(afterFirst, afterReplay, "a replay plans no row change");
        assertEquals(seededReportedAt, afterReplay.get("abc"));
        assertEquals(firstApply, afterReplay.get("ghi"));
        assertEquals(idsAfterFirst, workspaceIds(repository),
                "a replay neither recreates nor renumbers the rows");

        // Dropping the last row deletes it on the next application.
        repository.applySnapshot(
                Mono.just("winbox"),
                Mono.just(List.of(snapshot.get(0))),
                Mono.just(replay)).block();

        Map<String, Instant> afterDrop = reportedAtByRemoteId();
        assertEquals(Set.of("abc"), afterDrop.keySet());
        assertEquals(seededReportedAt, afterDrop.get("abc"));
    }

    // -------------------------------------------------------------- helpers

    private static WorkspaceRepository repository() {
        Map<Class<?>, Object> dependencies = new HashMap<>();
        dependencies.put(DataSource.class, dataSource);
        dependencies.put(JdbcTemplate.class, new JdbcTemplate(dataSource));
        dependencies.put(NamedParameterJdbcTemplate.class,
                new NamedParameterJdbcTemplate(dataSource));
        dependencies.put(JsonMapper.class, JsonMapper.builder()
                .addModule(new SimpleModule()
                        .addDeserializer(Bom.class, new Jackson3Deserializer()))
                .build());
        dependencies.put(Clock.class, Clock.systemUTC());
        return ServiceImplementations.with(WorkspaceRepository.class, dependencies);
    }

    private static Set<String> ids(List<NodeWorkspace> workspaces) {
        assertNotNull(workspaces, "the selected node must carry its workspaces");
        return workspaces.stream().map(NodeWorkspace::workspaceId).collect(Collectors.toSet());
    }

    private static void workspace(
            String nodeId, String remoteId, String title, String description,
            OffsetDateTime descriptionUpdatedAt) {
        jdbc.update("""
                insert into guild_workspace
                    (node_id, remote_id, title, description, description_updated_at, reported_at)
                values (?, ?, ?, ?, ?, ?)
                """,
                nodeId, remoteId, title, description, descriptionUpdatedAt,
                OffsetDateTime.parse("2026-12-20T00:00:00Z"));
    }

    /** Internal primary key by natural key for the winbox node's rows. */
    private static Map<String, Long> workspaceIds(WorkspaceRepository repository) {
        Map<String, List<NodeWorkspace>> rows = repository.findByNodeIds(
                Mono.just(List.of("winbox")),
                Mono.just(bom("""
                        {"nodes":{"workspaces":{
                          "id":"","title":"","description":"","descriptionUpdatedAt":""}}}
                        """))).block();
        assertNotNull(rows, "the read must answer");
        List<NodeWorkspace> winbox = rows.get("winbox");
        assertNotNull(winbox, "the node has rows after the first apply");
        Map<String, Long> ids = new HashMap<>();
        for (NodeWorkspace row : winbox) {
            assertTrue(row.id() != null && row.id() > 0,
                    "a stored row carries its internal primary key: " + row);
            ids.put(row.workspaceId(), row.id());
        }
        return ids;
    }

    /** reported_at by workspace id for the winbox node. */
    private static Map<String, Instant> reportedAtByRemoteId() {
        return jdbc.query(
                "select remote_id, reported_at from guild_workspace where node_id = 'winbox'",
                (rs, rowNum) -> Map.entry(
                        rs.getString("remote_id"),
                        rs.getObject("reported_at", OffsetDateTime.class).toInstant()))
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static Bom bom(String json) {
        try {
            return JsonMapper.builder()
                    .addModule(new SimpleModule()
                            .addDeserializer(Bom.class, new Jackson3Deserializer()))
                    .build()
                    .readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
