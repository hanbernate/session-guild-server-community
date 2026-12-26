package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.auth.GuildSignatures;
import io.github.hanbernate.guild.server.application.service.NodeRegistryService;
import io.github.hanbernate.guild.server.application.service.ServiceImplementations;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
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
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import javax.sql.DataSource;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The signature registry is managed by the database only: its snapshot
 * mirrors {@code guild_node} after {@code reload()} and nothing else — a node
 * that exists nowhere in the database (for example only in static
 * configuration) is unknown to it, and removing the row removes the identity.
 * The implementation is discovered from {@link NodeRegistry} with database
 * dependencies only, never by class name and never with config properties.
 */
class NodeRegistryDatabaseContractTest {

    private static DataSource dataSource;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void createSchema() {
        // One shared connection for schema and rows (see H2 2.4.240 cross-
        // connection CHECK false positives).
        dataSource = new SingleConnectionDataSource(
                "jdbc:h2:mem:guild-node-registry;DB_CLOSE_DELAY=-1", "sa", "", true);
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
    void theRegistryMirrorsTheDatabaseAndNothingElse() throws Exception {
        NodeRegistry registry = registry();
        KeyPair pair = ed25519();
        String publicKey = GuildSignatures.encodePublicKey(pair.getPublic());
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        seed("winbox", publicKey, fingerprint);

        registry.reload();

        Optional<NodeIdentity> found = registry.find("winbox");
        assertTrue(found.isPresent(), "a registered database row is resolvable");
        assertEquals("winbox", found.get().id());
        assertEquals(publicKey, GuildSignatures.encodePublicKey(found.get().publicKey()));
        assertEquals(fingerprint, found.get().fingerprint());
        assertEquals(GuildProtocol.AUTH_ED25519, found.get().authSource());
        assertTrue(found.get().enabled());
        assertEquals(1, registry.all().size());
        assertTrue(registry.findByFingerprint(fingerprint).isPresent());

        // A node that exists only outside the database is unknown: there is no
        // static configuration fallback.
        assertTrue(registry.find("config-only-node").isEmpty());
        assertTrue(registry.findByFingerprint("sha256:not-in-the-database").isEmpty());

        // The database is the single source of truth: dropping the row drops
        // the identity after the next reload.
        jdbc.update("delete from guild_node where node_id = 'winbox'");
        registry.reload();

        assertTrue(registry.find("winbox").isEmpty());
        assertTrue(registry.findByFingerprint(fingerprint).isEmpty());
        assertTrue(registry.all().isEmpty());
    }

    // -------------------------------------------------------------- helpers

    private static NodeRegistry registry() {
        Map<Class<?>, Object> jdbcDeps = new HashMap<>();
        jdbcDeps.put(DataSource.class, dataSource);
        jdbcDeps.put(JdbcTemplate.class, new JdbcTemplate(dataSource));
        jdbcDeps.put(NamedParameterJdbcTemplate.class,
                new NamedParameterJdbcTemplate(dataSource));
        jdbcDeps.put(JsonMapper.class, JsonMapper.builder()
                .addModule(new SimpleModule()
                        .addDeserializer(Bom.class, new Jackson3Deserializer()))
                .build());
        jdbcDeps.put(Clock.class, Clock.systemUTC());

        // Layered construction: the registry reads through the node port and
        // maps rows with the pure registry service, never with config.
        NodeRepository repository =
                ServiceImplementations.with(NodeRepository.class, jdbcDeps);
        NodeRegistryService registryService =
                ServiceImplementations.require(NodeRegistryService.class);

        Map<Class<?>, Object> dependencies = new HashMap<>(jdbcDeps);
        dependencies.put(NodeRepository.class, repository);
        dependencies.put(NodeRegistryService.class, registryService);
        return ServiceImplementations.with(NodeRegistry.class, dependencies);
    }

    private static void seed(String id, String publicKey, String fingerprint) {
        OffsetDateTime now = OffsetDateTime.now();
        jdbc.update("""
                insert into guild_node
                    (node_id, display_name, public_key, key_fingerprint, role_origin, role_worker,
                     enabled, link_state, created_at, updated_at)
                values (?, ?, ?, ?, true, true, true, 'ONLINE', ?, ?)
                """,
                id, id, publicKey, fingerprint, now, now);
    }

    private static KeyPair ed25519() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception failure) {
            throw new IllegalStateException("Ed25519 is not available", failure);
        }
    }
}
