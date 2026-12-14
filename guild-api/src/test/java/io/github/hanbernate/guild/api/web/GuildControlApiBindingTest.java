package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AppendQuestResponse;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CancelQuestResponse;
import io.github.hanbernate.guild.api.web.response.GuildEvent;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ReadyEvent;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.guild.api.web.response.WorkspaceRef;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the interface is a usable Spring WebFlux controller contract: type
 * mappings and parameter annotations are inherited by the implementation.
 */
class GuildControlApiBindingTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");

    @Test
    void mappingsAndParameterAnnotationsAreInherited() {
        WebTestClient client = WebTestClient.bindToController(new FakeController())
                .webFilter((exchange, chain) -> {
                    exchange.getAttributes().put(GuildPrincipal.ATTRIBUTE, CALLER);
                    return chain.filter(exchange);
                })
                .build();

        client.post()
                .uri("/guild-remote/v1/availableNodes")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"nodeId":"winbox"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"nodes\""));
                    assertTrue(body.contains("\"id\":\"winbox\""));
                    assertTrue(body.contains("\"workspaces\""));
                });

        client.post()
                .uri("/guild-remote/v1/quests/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"protocol":1,"questId":"q-1","workspace":"winbox/abc","quest":"do it",
                         "questValue":500,
                         "group":"render-team",
                         "access":{"owner":"rwx","group":"r-x","other":"---"},
                         "client":{"nodeId":"hub-dev","sessionId":"session-1","title":"Client"},
                         "guild":{"nodeId":"guild-hub","nodeName":"Hub","description":"hub"},
                         "files":[{"digest":"sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","name":"x","bytes":1}]}
                        """)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"sessionId\":\"session-1\"")));

        client.post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"status":"in_progress","limit":50}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"quests\"")));

        client.get()
                .uri("/guild-remote/v1/quests/q-1?sessionId=session-1")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"status\":\"in_progress\"")));

        client.post()
                .uri("/guild-remote/v1/blobs")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-Guild-File-Name", "note.txt")
                .bodyValue("abc".getBytes())
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"bytes\":3")));

        client.get()
                .uri("/guild-remote/v1/blobs/sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertEquals("abc", result.getResponseBody()));

        client.get()
                .uri("/guild-remote/v1/events")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectBody(String.class)
                .consumeWith(result -> {
                    assertTrue(result.getResponseBody().contains("event:ready"));
                    assertTrue(result.getResponseBody().contains("\"protocol\":1"));
                });
    }

    @RestController
    static final class FakeController implements GuildControlApi {

        @Override
        public Mono<AvailableNodesResponse> availableNodes(
                AvailableNodesRequest request, GuildPrincipal caller) {
            assertNotNull(request);
            AvailableNode node = new AvailableNode();
            node.setId("winbox");
            node.setName("Render box");
            node.setDescription("render worker");
            node.setWorkspaces(List.of(Workspace.of("winbox", "Render box", "abc", "Render workspace")));

            AvailableNodesResponse response = new AvailableNodesResponse();
            response.setNodes(List.of(node));
            return Mono.just(response);
        }

        @Override
        public Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
                PublishQuestRequest request, GuildPrincipal caller) {
            assertNotNull(request, "the request body must be resolved from the interface annotation");
            assertEquals("q-1", request.getQuestId());
            assertEquals(500L, request.getQuestValue());
            assertEquals("hub-dev", request.getClient().getNodeId());
            assertEquals("guild-hub", request.getGuild().getNodeId());
            assertEquals("render-team", request.getGroup());
            assertEquals("750", request.getAccess().mode());
            assertEquals(1, request.getFiles().size());

            WorkspaceRef workspace = new WorkspaceRef();
            workspace.setId(request.getWorkspace());
            workspace.setTitle("workspace");

            PublishQuestResponse response = new PublishQuestResponse();
            response.setQuestId(request.getQuestId());
            response.setSessionId("session-1");
            response.setTitle("title");
            response.setWorkspace(workspace);
            response.setPermission("workspace-write");
            response.setGroup(request.getGroup());
            response.setAccess(request.getAccess());
            response.setFiles(request.getFiles());
            response.setDuplicate(false);
            response.setNotes(List.of());
            return Mono.just(ResponseEntity.status(201).body(response));
        }

        @Override
        public Mono<QuestsQueryResponse> queryQuests(
                QuestsQueryRequest request, GuildPrincipal caller) {
            assertNotNull(request);
            assertEquals("in_progress", request.getStatus());

            QuestStatusResponse quest = new QuestStatusResponse();
            quest.setQuestId("q-1");
            quest.setSessionId("session-1");
            quest.setStatus("in_progress");
            quest.setRound(1);
            quest.setTitle("title");
            quest.setCheckedAt(1L);

            QuestsQueryResponse response = new QuestsQueryResponse();
            response.setQuests(List.of(quest));
            return Mono.just(response);
        }

        @Override
        public Mono<QuestStatusResponse> getQuestStatus(
                String questId, String sessionId, GuildPrincipal caller) {
            assertEquals("q-1", questId);
            assertEquals("session-1", sessionId);
            QuestStatusResponse response = new QuestStatusResponse();
            response.setQuestId(questId);
            response.setSessionId(sessionId);
            response.setStatus("in_progress");
            response.setRound(1);
            response.setTitle("title");
            response.setCheckedAt(1L);
            return Mono.just(response);
        }

        @Override
        public Mono<AppendQuestResponse> appendQuest(
                String questId, AppendQuestRequest request, GuildPrincipal caller) {
            return Mono.empty();
        }

        @Override
        public Mono<ResumeQuestResponse> resumeQuest(
                String questId, ResumeQuestRequest request, GuildPrincipal caller) {
            return Mono.empty();
        }

        @Override
        public Mono<CancelQuestResponse> cancelQuest(
                String questId, CancelQuestRequest request, GuildPrincipal caller) {
            return Mono.empty();
        }

        @Override
        public Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
                GuildPrincipal caller, String lastEventId) {
            ReadyEvent ready = new ReadyEvent();
            NodeRef node = new NodeRef();
            node.setId(caller.nodeId());
            node.setName(caller.nodeName());
            ready.setNode(node);
            return Flux.just(ServerSentEvent.<GuildEvent>builder(ready)
                    .event(ready.eventName())
                    .build());
        }

        @Override
        public Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
                GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
            assertEquals("note.txt", fileName);
            BlobUploadResponse response = new BlobUploadResponse();
            response.setDigest("sha256:" + "a".repeat(64));
            response.setBytes(3);
            return body.then(Mono.just(ResponseEntity.status(201).body(response)));
        }

        @Override
        public Mono<ResponseEntity<Flux<DataBuffer>>> downloadBlob(
                String digest, GuildPrincipal caller) {
            assertEquals("sha256:" + "a".repeat(64), digest);
            return Mono.just(ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(Flux.just(new DefaultDataBufferFactory().wrap("abc".getBytes()))));
        }
    }
}
