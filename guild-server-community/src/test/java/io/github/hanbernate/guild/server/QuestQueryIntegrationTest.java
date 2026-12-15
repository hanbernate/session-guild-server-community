package io.github.hanbernate.guild.server;

import io.github.hanbernate.guild.api.auth.GuildAuthToken;
import io.github.hanbernate.guild.api.auth.GuildSignatures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end query slice: signed HTTP request, projection read, jsonbom
 * projection, missing-item handling, ACL scoping.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class QuestQueryIntegrationTest {

    private static final String PATH = "/guild-remote/v1/quests";
    private static final KeyPair HUB_KEY = ed25519();
    private static final KeyPair OTHER_KEY = ed25519();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    private WebTestClient client;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:guild-query;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.sql.init.mode", () -> "always");
        registry.add("guild.data-dir", () -> "build/test-guild-data");

        registry.add("guild.nodes[0].id", () -> "hub-dev");
        registry.add("guild.nodes[0].name", () -> "Dev box");
        registry.add("guild.nodes[0].public-key",
                () -> GuildSignatures.encodePublicKey(HUB_KEY.getPublic()));
        registry.add("guild.nodes[0].origin", () -> "true");
        registry.add("guild.nodes[0].worker", () -> "true");
        registry.add("guild.nodes[0].enabled", () -> "true");

        registry.add("guild.nodes[1].id", () -> "other");
        registry.add("guild.nodes[1].name", () -> "Other box");
        registry.add("guild.nodes[1].public-key",
                () -> GuildSignatures.encodePublicKey(OTHER_KEY.getPublic()));
        registry.add("guild.nodes[1].origin", () -> "true");
        registry.add("guild.nodes[1].worker", () -> "true");
        registry.add("guild.nodes[1].enabled", () -> "true");
    }

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://127.0.0.1:" + port)
                .build();
        jdbc.execute("delete from guild_quest_round");
        jdbc.execute("delete from guild_quest_message");
        jdbc.execute("delete from guild_quest_attachment");
        jdbc.execute("delete from guild_quest_event");
        jdbc.execute("delete from guild_quest_snapshot");
        jdbc.execute("delete from guild_quest");
        jdbc.execute("delete from guild_workspace");
        jdbc.execute("delete from guild_group_member");
        jdbc.execute("delete from guild_group");
        jdbc.execute("delete from guild_node");

        seedNode("hub-dev", HUB_KEY);
        seedNode("other", OTHER_KEY);
        seedQuest("q-1", "hub-dev", "working");
        seedQuest("q-2", "other", "someone else's");
    }

    @Test
    void queryReturnsOnlyTheCallersQuestsAndMarksTheRestMissing() throws Exception {
        String body = """
                {"questIds":["q-1","q-missing","q-2"]}
                """;

        signedPost(body)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("")
                .jsonPath("$.data.quests.length()").isEqualTo(3)
                .jsonPath("$.data.quests[0].questId").isEqualTo("q-1")
                .jsonPath("$.data.quests[0].status").isEqualTo("in_progress")
                .jsonPath("$.data.quests[0].round").isEqualTo(1)
                .jsonPath("$.data.quests[0].summary").isEqualTo("working")
                .jsonPath("$.data.quests[0].title").isEqualTo("Render")
                .jsonPath("$.data.quests[0].artifacts[0].path").isEqualTo("/tmp/out.bin")
                .jsonPath("$.data.quests[0].files[0].name").isEqualTo("out.bin")
                .jsonPath("$.data.quests[1].questId").isEqualTo("q-missing")
                .jsonPath("$.data.quests[1].status").isEqualTo("missing")
                .jsonPath("$.data.quests[1].code").isEqualTo("not-found")
                .jsonPath("$.data.quests[2].status").isEqualTo("missing");
    }

    @Test
    void jsonBomSelectsOnlyTheRequestedFields() throws Exception {
        String body = """
                {"questIds":["q-1"],"bom":{"quests":{"questId":"","status":""}}}
                """;

        String response = signedPost(body)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

        assertTrue(response.contains("\"questId\":\"q-1\""), response);
        assertTrue(response.contains("\"status\":\"in_progress\""), response);
        assertFalse(response.contains("\"summary\":\"working\""), response);
    }

    @Test
    void jsonBomSelectsNestedAccessAndAttachments() throws Exception {
        String body = """
                {"questIds":["q-1"],"bom":{"quests":{
                  "questId":"",
                  "access":{"owner":"","group":"","other":""},
                  "artifacts":{"path":""},
                  "files":{"digest":""}
                }}}
                """;

        signedPost(body)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.quests[0].questId").isEqualTo("q-1")
                .jsonPath("$.data.quests[0].access.owner").isEqualTo("rwx")
                .jsonPath("$.data.quests[0].artifacts[0].path").isEqualTo("/tmp/out.bin")
                .jsonPath("$.data.quests[0].files[0].digest").isEqualTo("sha256:" + "a".repeat(64));
    }

    @Test
    void tamperedSignatureIsUnauthorized() throws Exception {
        String body = """
                {"questIds":["q-1"]}
                """;
        GuildAuthToken token = token(body, Instant.now().getEpochSecond(), "nonce-1");
        String tampered = token.encode().replaceAll("\\.[^.]+$", ".AAAA");

        client.post().uri(PATH)
                .header("X-Guild-Node", "hub-dev")
                .header("X-Guild-Auth", tampered)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body.getBytes(StandardCharsets.UTF_8))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.code").isEqualTo("unauthorized");
    }

    @Test
    void staleTimestampIsUnauthorized() {
        String body = """
                {"questIds":["q-1"]}
                """;
        GuildAuthToken token;
        try {
            token = token(body, Instant.now().getEpochSecond() - 3600, "nonce-2");
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }

        client.post().uri(PATH)
                .header("X-Guild-Node", "hub-dev")
                .header("X-Guild-Auth", token.encode())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body.getBytes(StandardCharsets.UTF_8))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.code").isEqualTo("unauthorized");
    }

    private WebTestClient.RequestHeadersSpec<?> signedPost(String body) throws Exception {
        GuildAuthToken token = token(body, Instant.now().getEpochSecond(), GuildSignatures.newNonce());
        return client.post().uri(PATH)
                .header("X-Guild-Node", "hub-dev")
                .header("X-Guild-Auth", token.encode())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body.getBytes(StandardCharsets.UTF_8));
    }

    private static GuildAuthToken token(String body, long timestamp, String nonce) throws Exception {
        return GuildSignatures.issueToken(
                HUB_KEY.getPrivate(),
                GuildSignatures.fingerprint(HUB_KEY.getPublic()),
                "POST",
                PATH,
                body.getBytes(StandardCharsets.UTF_8),
                timestamp,
                nonce);
    }

    private void seedNode(String id, KeyPair keyPair) {
        OffsetDateTime now = OffsetDateTime.now();
        jdbc.update("""
                insert into guild_node
                    (id, display_name, public_key, key_fingerprint, role_origin, role_worker,
                     enabled, link_state, created_at, updated_at)
                values (?, ?, ?, ?, true, true, true, 'ONLINE', ?, ?)
                """,
                id,
                id,
                GuildSignatures.encodePublicKey(keyPair.getPublic()),
                GuildSignatures.fingerprint(keyPair.getPublic()),
                now,
                now);
    }

    private void seedQuest(String questId, String origin, String summary) {
        OffsetDateTime now = OffsetDateTime.now();
        jdbc.update("""
                insert into guild_quest
                    (quest_id, origin_node_id, target_node_id, target_workspace_id,
                     target_workspace_title, group_id, access_mode, title, quest_text,
                     quest_value, requested_sandbox_permission, status, round_no, request_hash,
                     created_at, updated_at, last_event_version)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                questId,
                origin,
                "hub-dev",
                "workspace-1",
                "Workspace",
                "group-1",
                "rwxr-x---",
                "Render",
                "do the thing",
                0L,
                "workspace-write",
                "IN_PROGRESS",
                1,
                "hash-" + questId,
                now,
                now,
                1);
        jdbc.update("""
                insert into guild_quest_round
                    (quest_id, round_no, state, summary, artifacts_json, files_json, opened_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                questId,
                1,
                "OPEN",
                summary,
                "[{\"path\":\"/tmp/out.bin\",\"exists\":true,\"bytes\":3}]",
                "[{\"digest\":\"sha256:" + "a".repeat(64) + "\",\"name\":\"out.bin\",\"bytes\":3}]",
                now);
    }

    private static KeyPair ed25519() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception failure) {
            throw new IllegalStateException("Ed25519 is not available", failure);
        }
    }
}
