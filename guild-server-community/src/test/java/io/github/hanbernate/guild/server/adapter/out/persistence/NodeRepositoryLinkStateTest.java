package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.application.service.ServiceImplementations;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Discovery read of the node port: the availability filter must accept both
 * {@code link_state = UNKNOWN} (a node that has never been seen, e.g. right
 * after the startup reset) and {@code ONLINE}, and must never return
 * {@code OFFLINE} or {@code DISABLED} rows. Runs against a real H2 schema
 * without starting Spring; the repository implementation is discovered from
 * the interface, never by class name.
 */
class NodeRepositoryLinkStateTest {

    private static DataSource dataSource;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void createSchema() {
        // One shared connection for schema and rows: H2 2.4.240 can raise a
        // false CHECK violation when the table is created on another
        // connection than the inserts.
        dataSource = new SingleConnectionDataSource(
                "jdbc:h2:mem:guild-node-linkstate;DB_CLOSE_DELAY=-1", "sa", "", true);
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
    void cleanNodeTable() {
        jdbc.update("delete from guild_workspace");
        jdbc.update("delete from guild_node");
    }

    @Test
    void discoveryAcceptsUnknownAndOnlineButNeverOfflineOrDisabled() {
        NodeRepository repository = repository();

        seed("node-unknown", "UNKNOWN");
        seed("node-online", "ONLINE");
        seed("node-offline", "OFFLINE");
        seed("node-disabled", "DISABLED");

        List<NodeProjection> rows = repository.findAvailable(
                Mono.just(new NodeQueryFilter(null, null)),
                Mono.just(selection())).block();

        assertNotNull(rows, "the discovery read must answer a result");
        Set<String> ids = rows.stream()
                .map(NodeProjection::id)
                .collect(Collectors.toSet());
        assertEquals(Set.of("node-unknown", "node-online"), ids,
                "discovery accepts UNKNOWN + ONLINE only");
    }

    // -------------------------------------------------------------- helpers

    private static NodeRepository repository() {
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
        return ServiceImplementations.with(NodeRepository.class, dependencies);
    }

    private static Bom selection() {
        try {
            return JsonMapper.builder()
                    .addModule(new SimpleModule()
                            .addDeserializer(Bom.class, new Jackson3Deserializer()))
                    .build()
                    .readValue("""
                            {"nodes":{"id":"","name":"","groups":""}}
                            """, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void seed(String id, String linkState) {
        OffsetDateTime now = OffsetDateTime.now();
        jdbc.update("""
                insert into guild_node
                    (node_id, display_name, public_key, key_fingerprint, role_origin, role_worker,
                     enabled, link_state, created_at, updated_at)
                values (?, ?, ?, ?, true, true, true, ?, ?, ?)
                """,
                id,
                id,
                "spki-" + id,
                "fp-" + id,
                linkState,
                now,
                now);
    }
}
