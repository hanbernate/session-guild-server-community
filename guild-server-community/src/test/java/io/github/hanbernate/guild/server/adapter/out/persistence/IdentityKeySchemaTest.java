package io.github.hanbernate.guild.server.adapter.out.persistence;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Internal identity keys of the pre-release schema: {@code guild_node} and
 * {@code guild_workspace} carry an auto-increment primary key {@code id}, the
 * business keys ({@code node_id}, {@code (node_id, remote_id)}) stay unique,
 * the workspace foreign key targets {@code guild_node.node_id}, and deleting a
 * node cascades to its workspaces. Runs on one shared H2 connection without
 * starting Spring.
 */
class IdentityKeySchemaTest {

    private static DataSource dataSource;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void createSchema() {
        // One shared connection for schema and rows: H2 2.4.240 can raise a
        // false CHECK violation when the table is created on another
        // connection than the inserts.
        dataSource = new SingleConnectionDataSource(
                "jdbc:h2:mem:guild-identity-keys;DB_CLOSE_DELAY=-1", "sa", "", true);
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
    void clean() {
        jdbc.update("delete from guild_workspace");
        jdbc.update("delete from guild_node");
    }

    @Test
    void nodeInternalIdIsGeneratedAndTheBusinessKeyIsUnique() {
        insertNode("winbox");
        insertNode("other");

        long winboxId = internalNodeId("winbox");
        long otherId = internalNodeId("other");
        assertTrue(winboxId > 0, "the primary key is an identity column");
        assertTrue(otherId > 0, "the primary key is an identity column");
        assertNotEquals(winboxId, otherId, "each node gets its own internal id");

        // The business key is unique even though the primary key is internal.
        assertThrows(DataIntegrityViolationException.class, () -> insertNode("winbox"));
        assertEquals(2, rowCount("guild_node"), "the failed insert stored nothing");
    }

    @Test
    void workspaceNaturalKeyIsUniqueAndIdGenerated() {
        insertNode("winbox");

        insertWorkspace("winbox", "abc");
        insertWorkspace("winbox", "def");
        long abcId = internalWorkspaceId("winbox", "abc");
        long defId = internalWorkspaceId("winbox", "def");
        assertTrue(abcId > 0 && defId > 0, "each workspace gets its own internal id");
        assertNotEquals(abcId, defId);

        // (node_id, remote_id) stays the unique natural key.
        assertThrows(DataIntegrityViolationException.class,
                () -> insertWorkspace("winbox", "abc"));
        assertEquals(2, rowCount("guild_workspace"), "the failed insert stored nothing");

        // The foreign key targets guild_node.node_id: an unknown business key
        // is rejected even though internal ids are unrelated.
        assertThrows(DataIntegrityViolationException.class,
                () -> insertWorkspace("ghost", "zzz"));
        assertEquals(2, rowCount("guild_workspace"), "the failed insert stored nothing");
    }

    @Test
    void deletingANodeByBusinessKeyCascadesItsWorkspaces() {
        insertNode("winbox");
        insertWorkspace("winbox", "abc");
        insertWorkspace("winbox", "def");
        assertEquals(2, rowCount("guild_workspace"));

        jdbc.update("delete from guild_node where node_id = 'winbox'");

        assertEquals(0, rowCount("guild_node"));
        assertEquals(0, rowCount("guild_workspace"),
                "the workspace foreign key cascades from guild_node.node_id");
    }

    // -------------------------------------------------------------- helpers

    private static void insertNode(String nodeId) {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-20T00:00:00Z");
        jdbc.update("""
                insert into guild_node
                    (node_id, display_name, public_key, key_fingerprint, role_origin, role_worker,
                     enabled, link_state, created_at, updated_at)
                values (?, ?, ?, ?, true, true, true, 'ONLINE', ?, ?)
                """,
                nodeId, nodeId, "spki-" + nodeId, "fp-" + nodeId, now, now);
    }

    private static void insertWorkspace(String nodeId, String remoteId) {
        jdbc.update("""
                insert into guild_workspace
                    (node_id, remote_id, title, description, description_updated_at, reported_at)
                values (?, ?, ?, ?, ?, ?)
                """,
                nodeId, remoteId, "Desk", "",
                OffsetDateTime.parse("2026-12-19T08:00:00Z"),
                OffsetDateTime.parse("2026-12-20T00:00:00Z"));
    }

    private static long internalNodeId(String nodeId) {
        return jdbc.queryForObject(
                "select id from guild_node where node_id = ?", Long.class, nodeId);
    }

    private static long internalWorkspaceId(String nodeId, String remoteId) {
        return jdbc.queryForObject(
                "select id from guild_workspace where node_id = ? and remote_id = ?",
                Long.class, nodeId, remoteId);
    }

    private static int rowCount(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
