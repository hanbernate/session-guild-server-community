package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.orchestrator.GuildOrchestrator;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.Quest;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives the shared adapter end to end: the controller owns the envelope, the
 * status codes, the SSE framing and the error mapping, while the fake
 * orchestrator only supplies business payloads.
 */
class GuildControlApiBindingTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");

    private static WebTestClient client(GuildOrchestrator orchestrator) {
        return WebTestClient.bindToController(new GuildControlController(orchestrator))
                .webFilter((exchange, chain) -> {
                    exchange.getAttributes().put(GuildPrincipal.ATTRIBUTE, CALLER);
                    return chain.filter(exchange);
                })
                .build();
    }

    @Test
    void controllerWrapsPayloadsAndKeepsTheWireShape() {
        WebTestClient client = client(new FakeOrchestrator());

        client.post()
                .uri("/guild-remote/v1/availableNodes")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"nodeId":"winbox","group":"render-team"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"code\":\"\""), body);
                    assertTrue(body.contains("\"data\":{"), body);
                    assertFalse(body.contains("\"ok\""), body);
                    assertTrue(body.contains("\"nodes\""));
                    assertTrue(body.contains("\"id\":\"winbox\""));
                    assertTrue(body.contains("\"groups\":[\"render-team\"]"));
                    assertTrue(body.contains("\"workspaces\""));
                });

        client.post()
                .uri("/guild-remote/v1/quests/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"workspace":"winbox/abc","quest":"do it",
                         "questValue":500,
                         "group":"render-team",
                         "access":{"owner":"rwx","group":"r-x","other":"---"},
                         "client":{"nodeId":"hub-dev","sessionId":"session-1","title":"Client"},
                         "files":[{"digest":"sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","name":"x","bytes":1}]}
                        """)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"questId\":\"q-1\""), body);
                    assertFalse(body.contains("sessionId"), body);
                });

        client.post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"questIds":["q-1"]}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"quests\"")));

        client.post()
                .uri("/guild-remote/v1/blobs")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-Guild-File-Name", "note.txt")
                .bodyValue("abc".getBytes())
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"bytes\":3")));

        client.post()
                .uri("/guild-remote/v1/quests/q-1/append")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"message":"go on","round":2}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"data\":{}")));

        client.post()
                .uri("/guild-remote/v1/quests/q-1/resume")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"restored\":true"), body);
                    assertTrue(body.contains("\"delivered\":true"), body);
                });

        client.post()
                .uri("/guild-remote/v1/quests/q-1/report")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"round":1,"status":"completed","summary":"done",
                         "artifacts":[{"path":"/work/out/frame.exr","exists":true,"bytes":1024}]}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"data\":{}")));

        client.get()
                .uri("/guild-remote/v1/events")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectBody(String.class)
                .consumeWith(result -> {
                    assertTrue(result.getResponseBody().contains("event:ready"));
                    assertTrue(result.getResponseBody().contains("\"node\""));
                });
    }

    @Test
    void idempotentReplayIsTwoHundredNotCreated() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();
        orchestrator.duplicate = true;

        client(orchestrator)
                .post()
                .uri("/guild-remote/v1/quests/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"workspace":"winbox/abc","quest":"do it"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"duplicate\":true")));
    }

    @Test
    void orchestratorFailuresBecomeOneWireErrorShape() {
        GuildOrchestrator failing = new FakeOrchestrator() {
            @Override
            public Mono<QuestsQueryResponse.Data> query(
                    GuildPrincipal caller, QuestsQueryRequest request) {
                return Mono.error(new GuildException(GuildErrorCode.CONFLICT, "already exists"));
            }
        };

        client(failing)
                .post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"questIds":["q-1"]}
                        """)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"code\":\"conflict\""), body);
                    assertTrue(body.contains("\"error\":\"already exists\""), body);
                    // No business payload: null, or omitted by the serializer.
                    assertTrue(!body.contains("\"data\"") || body.contains("\"data\":null"), body);
                });
    }

    static class FakeOrchestrator implements GuildOrchestrator {

        boolean duplicate = false;

        @Override
        public Mono<AvailableNodesResponse.Data> availableNodes(
                GuildPrincipal caller, AvailableNodesRequest request) {
            assertNotNull(request);
            assertEquals("render-team", request.getGroup());
            AvailableNode node = new AvailableNode();
            node.setId("winbox");
            node.setName("Render box");
            node.setDescription("render worker");
            node.setGroups(List.of("render-team"));
            node.setWorkspaces(List.of(Workspace.of("winbox", "abc", "Render workspace")));
            return Mono.just(new AvailableNodesResponse.Data(List.of(node)));
        }

        @Override
        public Mono<PublishQuestResponse.Data> publish(
                GuildPrincipal caller, PublishQuestRequest request) {
            assertNotNull(request, "the request body must be resolved from the interface annotation");
            assertEquals("hub-dev", request.getClient() == null ? "hub-dev" : request.getClient().getNodeId());
            assertTrue(request.getFiles() != null);

            PublishQuestResponse.Data data = new PublishQuestResponse.Data();
            data.setQuestId("q-1");
            data.setDuplicate(duplicate);
            data.setNotes(List.of());
            return Mono.just(data);
        }

        @Override
        public Mono<QuestsQueryResponse.Data> query(
                GuildPrincipal caller, QuestsQueryRequest request) {
            assertNotNull(request);
            assertEquals(List.of("q-1"), request.getQuestIds());

            Quest quest = new Quest();
            quest.setQuestId("q-1");
            quest.setStatus("in_progress");
            quest.setRound(1);
            quest.setTitle("title");
            quest.setCheckedAt(1L);
            return Mono.just(new QuestsQueryResponse.Data(List.of(quest)));
        }

        @Override
        public Mono<Void> append(
                GuildPrincipal caller, String questId, AppendQuestRequest request) {
            assertEquals("q-1", questId);
            assertEquals("go on", request.getMessage());
            assertEquals(2, request.getRound());
            return Mono.empty();
        }

        @Override
        public Mono<Void> report(
                GuildPrincipal caller, String questId, ReportQuestRequest request) {
            assertEquals("q-1", questId);
            assertEquals(1, request.getRound());
            assertEquals("completed", request.getStatus());
            assertEquals("done", request.getSummary());
            assertEquals(1, request.getArtifacts().size());
            return Mono.empty();
        }

        @Override
        public Mono<ResumeQuestResponse.Data> resume(
                GuildPrincipal caller, String questId, ResumeQuestRequest request) {
            assertEquals("q-1", questId);
            ResumeQuestResponse.Data data = new ResumeQuestResponse.Data();
            data.setRestored(true);
            data.setDelivered(true);
            return Mono.just(data);
        }

        @Override
        public Mono<BlobUploadResponse.Data> upload(
                GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
            assertEquals("note.txt", fileName);
            BlobUploadResponse.Data data = new BlobUploadResponse.Data();
            data.setDigest("sha256:" + "a".repeat(64));
            data.setBytes(3);
            return body.then(Mono.just(data));
        }

        @Override
        public Flux<GuildEvent> events(GuildPrincipal caller, String lastEventId) {
            ReadyEvent ready = new ReadyEvent();
            NodeRef node = new NodeRef();
            node.setId(caller.nodeId());
            node.setName(caller.nodeName());
            ready.setNode(node);
            return Flux.just(ready);
        }
    }
}
