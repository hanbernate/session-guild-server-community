package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.http.MediaType;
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
    void mappingsAndRequestAttributeAreInherited() {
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
                    String body = result.getResponseBody();
                    assertTrue(body.contains("\"ok\":true"));
                    assertTrue(body.contains("\"id\":\"guild-hub\""));
                });

        var healthResult = client.get()
                .uri("/guild-remote/v1/health")
                .exchange()
                .expectBody(String.class)
                .returnResult();
        assertTrue(healthResult.getStatus().is2xxSuccessful(),
                () -> "health status=" + healthResult.getStatus() + " body=" + healthResult.getResponseBody());
        assertTrue(healthResult.getResponseBody().contains("\"id\":\"hub-dev\""));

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
            return Mono.just(IdentityResponse.ed25519(
                    new NodeRef("guild-hub", "Hub"),
                    new Capabilities(true, 1024L, 2, 2048L, "linux", "amd64"),
                    "public-key",
                    "fingerprint"
            ));
        }

        @Override
        public Mono<HealthResponse> getHealth(GuildPrincipal caller) {
            assertNotNull(caller, "the principal request attribute must be resolved");
            return Mono.just(new HealthResponse(
                    true, 1, new NodeRef(caller.nodeId(), caller.nodeName()),
                    new Capabilities(true, 1024L, 2, 2048L, "linux", "amd64"),
                    "test", null
            ));
        }

        @Override
        public Mono<ListWorkspacesResponse> listWorkspaces(GuildPrincipal caller, String nodeId) {
            return Mono.empty();
        }

        @Override
        public Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
                PublishQuestRequest request, GuildPrincipal caller) {
            assertNotNull(request, "the request body must be resolved from the interface annotation");
            assertEquals("q-1", request.questId());
            assertEquals("unattended", request.mode());
            assertEquals(1, request.files().size());
            return Mono.just(ResponseEntity.status(201).body(new PublishQuestResponse(
                    true, 1, request.questId(), "session-1", "title",
                    new WorkspaceRef(request.workspace(), "workspace"),
                    "workspace-write", request.mode(), request.files(),
                    false, List.of(), null
            )));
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
            return Mono.just(new QuestStatusResponse(
                    true, 1, questId, sessionId, "in_progress", 1,
                    null, null, List.of(), List.of(), "title",
                    false, false, false, 1L, false, null, null, null
            ));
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
            ReadyEvent ready = new ReadyEvent(
                    1, new NodeRef(caller.nodeId(), caller.nodeName()), null
            );
            return Flux.just(ServerSentEvent.<GuildEvent>builder(ready)
                    .event(ready.eventName())
                    .build());
        }

        @Override
        public Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
                GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
            assertEquals("note.txt", fileName);
            return body.then(Mono.just(ResponseEntity.status(201).body(new BlobUploadResponse(
                    true, 1, "sha256:" + "a".repeat(64), 3
            ))));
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
