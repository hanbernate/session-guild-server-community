package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.BatchStatusRequest;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AppendQuestResponse;
import io.github.hanbernate.guild.api.web.response.BatchStatusResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CancelQuestResponse;
import io.github.hanbernate.guild.api.web.response.GuildEvent;
import io.github.hanbernate.guild.api.web.response.HealthResponse;
import io.github.hanbernate.guild.api.web.response.IdentityResponse;
import io.github.hanbernate.guild.api.web.response.ListWorkspacesResponse;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.response.ReadyEvent;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.TrustedNode;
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

        client.get()
                .uri("/guild-remote/v1/identity")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    assertTrue(result.getResponseBody().contains("\"ok\":true"));
                    assertTrue(result.getResponseBody().contains("\"id\":\"guild-hub\""));
                });

        var healthResult = client.get()
                .uri("/guild-remote/v1/health")
                .exchange()
                .expectBody(String.class)
                .returnResult();
        assertTrue(healthResult.getStatus().is2xxSuccessful(),
                () -> "health status=" + healthResult.getStatus() + " body=" + healthResult.getResponseBody());
        assertTrue(healthResult.getResponseBody().contains("\"id\":\"hub-dev\""));

        client.get()
                .uri("/guild-remote/v1/workspaces?nodeId=winbox")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"nodes\""));
                    assertTrue(body.contains("\"publicKey\":\"winbox-pub\""));
                    assertTrue(body.contains("\"id\":\"winbox/abc\""));
                });

        client.post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"protocol":1,"questId":"q-1","workspace":"winbox/abc","quest":"do it",
                         "mode":"unattended","files":[{"digest":"sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","name":"x","bytes":1}]}
                        """)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class)
                .consumeWith(result -> assertTrue(result.getResponseBody().contains("\"sessionId\":\"session-1\"")));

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
        public Mono<IdentityResponse> getIdentity() {
            IdentityResponse response = new IdentityResponse();
            response.setNode(node("guild-hub", "Hub"));
            response.setDescription("test node");
            response.setPublicKey("public-key");
            response.setFingerprint("fingerprint");
            return Mono.just(response);
        }

        @Override
        public Mono<HealthResponse> getHealth(GuildPrincipal caller) {
            assertNotNull(caller, "the principal request attribute must be resolved");
            HealthResponse response = new HealthResponse();
            response.setNode(node(caller.nodeId(), caller.nodeName()));
            response.setDescription("test node");
            response.setPlugin("test");
            return Mono.just(response);
        }

        @Override
        public Mono<ListWorkspacesResponse> listWorkspaces(GuildPrincipal caller, String nodeId) {
            assertEquals("winbox", nodeId);

            TrustedNode trusted = new TrustedNode();
            trusted.setId("winbox");
            trusted.setName("Render box");
            trusted.setDescription("render worker");
            trusted.setPublicKey("winbox-pub");
            trusted.setFingerprint("winbox-fp");

            Workspace workspace = Workspace.of("winbox", "Render box", "abc", "Render workspace");

            ListWorkspacesResponse response = new ListWorkspacesResponse();
            response.setNodes(List.of(trusted));
            response.setWorkspaces(List.of(workspace));
            return Mono.just(response);
        }

        @Override
        public Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
                PublishQuestRequest request, GuildPrincipal caller) {
            assertNotNull(request, "the request body must be resolved from the interface annotation");
            assertEquals("q-1", request.getQuestId());
            assertEquals("unattended", request.getMode());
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
            response.setMode(request.getMode());
            response.setFiles(request.getFiles());
            response.setDuplicate(false);
            response.setNotes(List.of());
            return Mono.just(ResponseEntity.status(201).body(response));
        }

        @Override
        public Mono<BatchStatusResponse> batchQuestStatus(
                BatchStatusRequest request, GuildPrincipal caller) {
            return Mono.empty();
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
            ready.setNode(node(caller.nodeId(), caller.nodeName()));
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

        private static NodeRef node(String id, String name) {
            NodeRef node = new NodeRef();
            node.setId(id);
            node.setName(name);
            return node;
        }

    }
}
