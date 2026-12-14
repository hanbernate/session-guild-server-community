package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.guild.server.application.orchestrator.AppendQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildQuestCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildQuestQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.QuestAclView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQuery;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.QuestView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistrationResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The community HTTP adapter is the only place that maps wire DTOs to
 * fine-grained orchestration commands/queries and back. These tests pin that
 * mapping; jsonbom selection is exercised by the orchestrator integration test.
 */
class GuildControlControllerTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");
    private static final String DIGEST = "sha256:" + "a".repeat(64);

    private static WebTestClient client(FakeOrchestrator orchestrator) {
        return WebTestClient.bindToController(new GuildControlController(
                        orchestrator, orchestrator, orchestrator,
                        orchestrator, orchestrator, orchestrator,
                        new EventWireMapper()))
                .webFilter((exchange, chain) -> {
                    exchange.getAttributes().put(GuildPrincipal.ATTRIBUTE, CALLER);
                    return chain.filter(exchange);
                })
                .build();
    }

    @Test
    void publishMapsWireRequestToCommandAndUsesTheAuthenticatedClient() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/quests/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"workspace":"winbox/abc","title":"Render","quest":"do it",
                         "questValue":5,"group":"render-team",
                         "access":{"owner":"rwx","group":"r-x","other":"---"},
                         "client":{"nodeId":"spoofed","nodeName":"Spoof","sessionId":"s1","title":"Client"},
                         "files":[{"digest":"sha256:%s","name":"a.bin","bytes":3}]}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.data.questId").isEqualTo("q-1")
                .jsonPath("$.data.duplicate").isEqualTo(false)
                .jsonPath("$.data.relay.originNodeId").isEqualTo("hub-dev");

        PublishQuestCommand command = orchestrator.publish.get();
        assertNotNull(command);
        assertEquals("winbox", command.workspace().nodeId());
        assertEquals("abc", command.workspace().remoteId());
        assertEquals("do it", command.quest());
        assertEquals(5, command.questValue());
        assertEquals("render-team", command.groupId());
        assertEquals("rwxr-x---", command.access().symbolic());
        assertEquals("hub-dev", command.client().nodeId());
        assertEquals("Spoof", command.client().nodeName());
        assertEquals(1, command.files().size());
        assertEquals(DIGEST, command.files().get(0).digest());
    }

    @Test
    void duplicatePublishIsTwoHundred() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();
        orchestrator.duplicate = true;

        client(orchestrator).post()
                .uri("/guild-remote/v1/quests/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"workspace":"winbox/abc","quest":"do it"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.duplicate").isEqualTo(true);
    }

    @Test
    void queryMapsSelectedResultAndKeepsMissingItems() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"questIds":["q-1","q-missing"]}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.quests[0].questId").isEqualTo("q-1")
                .jsonPath("$.data.quests[0].status").isEqualTo("in_progress")
                .jsonPath("$.data.quests[0].summary").isEqualTo("working")
                .jsonPath("$.data.quests[0].artifacts[0].path").isEqualTo("/tmp/out.bin")
                .jsonPath("$.data.quests[1].status").isEqualTo("missing")
                .jsonPath("$.data.quests[1].code").isEqualTo("not-found");

        QuestQuery query = orchestrator.query.get();
        assertEquals(List.of("q-1", "q-missing"), query.questIds());
    }

    @Test
    void workspaceRegistrationMapsToCommand() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/workspaces")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"workspaces":[{"id":"abc","title":"Render"},{"id":"def"}]}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.count").isEqualTo(2);

        assertEquals(2, orchestrator.register.get().workspaces().size());
        assertEquals("abc", orchestrator.register.get().workspaces().get(0).remoteId());
    }

    @Test
    void downloadMapsToQueryAndSetsStreamingHeaders() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).get()
                .uri("/guild-remote/v1/quests/q-1/blobs/" + DIGEST)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .expectHeader().valueEquals("X-Guild-File-Name", "note.txt")
                .expectHeader().valueEquals("X-Guild-Digest", DIGEST)
                .expectBody(byte[].class)
                .isEqualTo("abc".getBytes(StandardCharsets.UTF_8));

        BlobDownloadQuery query = orchestrator.download.get();
        assertEquals("q-1", query.questId());
        assertEquals(DIGEST, query.digest());
    }

    @Test
    void malformedDownloadDigestIsFourHundred() {
        client(new FakeOrchestrator()).get()
                .uri("/guild-remote/v1/quests/q-1/blobs/not-a-digest")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("request");
    }

    @Test
    void readyEventIsFramedAsSse() {
        client(new FakeOrchestrator()).get()
                .uri("/guild-remote/v1/events")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("event:ready"), body);
                    assertTrue(body.contains("\"node\""), body);
                });
    }

    @Test
    void reportedEventCarriesAttachmentDescriptors() {
        FakeOrchestrator withReport = new FakeOrchestrator() {
            @Override
            public Flux<GuildStreamEvent> events(
                    Mono<EventStreamQuery> query, Mono<GuildPrincipal> caller) {
                return Flux.just(new GuildStreamEvent.QuestReported(
                        "q-1", 1, io.github.hanbernate.guild.api.model.QuestOutcome.COMPLETED, "done",
                        List.of(), List.of(new FileRef(DIGEST, "out.bin", 3)), 1L, false));
            }
        };

        client(withReport).get()
                .uri("/guild-remote/v1/events")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("event:quest.reported"), body);
                    assertTrue(body.contains("\"files\""), body);
                    assertTrue(body.contains("\"name\":\"out.bin\""), body);
                });
    }

    @Test
    void orchestratorFailureBecomesOneWireErrorShape() {
        FakeOrchestrator failing = new FakeOrchestrator() {
            @Override
            public Mono<QuestQueryResult> query(
                    Mono<QuestQuery> query, Mono<GuildPrincipal> caller) {
                return Mono.error(new GuildException(GuildErrorCode.CONFLICT, "already exists"));
            }
        };

        client(failing).post()
                .uri("/guild-remote/v1/quests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"questIds":["q-1"]}
                        """)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("conflict")
                .jsonPath("$.error").isEqualTo("already exists");
    }

    private static class FakeOrchestrator implements
            GuildNodeOrchestrator,
            GuildQuestCommandOrchestrator,
            GuildQuestQueryOrchestrator,
            GuildWorkspaceOrchestrator,
            GuildBlobOrchestrator,
            GuildEventOrchestrator {

        boolean duplicate;
        final AtomicReference<PublishQuestCommand> publish = new AtomicReference<>();
        final AtomicReference<QuestQuery> query = new AtomicReference<>();
        final AtomicReference<RegisterWorkspacesCommand> register = new AtomicReference<>();
        final AtomicReference<BlobDownloadQuery> download = new AtomicReference<>();

        @Override
        public Mono<AvailableNodesResult> availableNodes(
                Mono<AvailableNodesQuery> query, Mono<GuildPrincipal> caller) {
            return Mono.just(new AvailableNodesResult(List.of(
                    new NodeView("winbox", "Render", "worker", List.of("render-team"),
                            List.of(new WorkspaceView(new WorkspaceKey("winbox", "abc"), "Render"))))));
        }

        @Override
        public Mono<WorkspaceRegistrationResult> register(
                Mono<RegisterWorkspacesCommand> command, Mono<GuildPrincipal> caller) {
            return command.doOnNext(register::set)
                    .map(value -> new WorkspaceRegistrationResult(value.workspaces().size()));
        }

        @Override
        public Mono<PublishQuestResult> publish(
                Mono<PublishQuestCommand> command, Mono<GuildPrincipal> caller) {
            return command.doOnNext(publish::set)
                    .map(value -> new PublishQuestResult(
                            "q-1", duplicate, List.of("queued"), "hub-dev", "winbox"));
        }

        @Override
        public Mono<QuestQueryResult> query(
                Mono<QuestQuery> request, Mono<GuildPrincipal> caller) {
            return request.doOnNext(query::set).map(value -> {
                QuestView found = new QuestView();
                found.setQuestId("q-1");
                found.setStatus(QuestStatus.IN_PROGRESS);
                found.setRound(1);
                found.setSummary("working");
                found.setArtifacts(List.of(QuestArtifactView.from(
                        new ArtifactRef("/tmp/out.bin", "out", true, 3L, false))));
                found.setFiles(List.of());
                found.setTitle("Render");
                found.setGroupId("render-team");
                found.setAccess(new QuestAclView("rwx", "r-x", "---"));
                found.setCheckedAt(1L);
                found.setMissing(false);

                List<QuestView> views = value.questIds().stream()
                        .map(id -> id.equals("q-1")
                                ? found
                                : QuestView.missing(id, "not-found", "gone"))
                        .toList();
                return new QuestQueryResult(views);
            });
        }

        @Override
        public Mono<Void> report(
                Mono<ReportQuestCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.empty();
        }

        @Override
        public Mono<Void> append(
                Mono<AppendQuestCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.empty();
        }

        @Override
        public Mono<ResumeQuestResult> resume(
                Mono<ResumeQuestCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.just(new ResumeQuestResult(true, true));
        }

        @Override
        public Mono<BlobRef> upload(
                Mono<BlobUploadCommand> command,
                Flux<DataBuffer> body,
                Mono<GuildPrincipal> caller) {
            return body.then(Mono.just(new BlobRef(DIGEST, 3)));
        }

        @Override
        public Mono<BlobDownload> download(
                Mono<BlobDownloadQuery> query, Mono<GuildPrincipal> caller) {
            return query.doOnNext(download::set).map(value -> {
                DataBuffer buffer = new DefaultDataBufferFactory()
                        .wrap("abc".getBytes(StandardCharsets.UTF_8));
                return new BlobDownload("note.txt", DIGEST, 3, Flux.just(buffer));
            });
        }

        @Override
        public Flux<GuildStreamEvent> events(
                Mono<EventStreamQuery> query, Mono<GuildPrincipal> caller) {
            return Flux.just(new GuildStreamEvent.Ready("guild-hub", "Hub", "Community"));
        }
    }
}
