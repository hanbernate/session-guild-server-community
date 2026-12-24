package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.guild.server.application.orchestrator.AppendCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionAclView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionResult;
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
                .uri("/guild-remote/v1/commissions/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"node":"winbox","workspace":"abc","title":"Render","commission":"do it",
                         "commissionValue":5,"group":"render-team",
                         "access":{"owner":"rwx","group":"r-x","other":"---"},
                         "client":{"nodeId":"spoofed","nodeName":"Spoof","sessionId":"s1","title":"Client"},
                         "files":[{"digest":"sha256:%s","name":"a.bin","bytes":3}]}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.data.commissionId").isEqualTo("q-1")
                .jsonPath("$.data.duplicate").isEqualTo(false);

        PublishCommissionCommand command = orchestrator.publish.get();
        assertNotNull(command);
        assertEquals("winbox", command.workspace().nodeId());
        assertEquals("abc", command.workspace().remoteId());
        assertEquals("do it", command.commission());
        assertEquals(5, command.commissionValue());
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
                .uri("/guild-remote/v1/commissions/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"node":"winbox","workspace":"abc","commission":"do it"}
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
                .uri("/guild-remote/v1/commissions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"commissionIds":["q-1","q-missing"]}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.commissions[0].commissionId").isEqualTo("q-1")
                .jsonPath("$.data.commissions[0].status").isEqualTo("in_progress")
                .jsonPath("$.data.commissions[0].currentRound.latestReport.summary").isEqualTo("working")
                .jsonPath("$.data.commissions[0].currentRound.latestReport.artifacts[0].file")
                .isEqualTo(0)
                .jsonPath("$.data.commissions[0].currentRound.latestReport.artifacts[0].description")
                .isEqualTo("out")
                .jsonPath("$.data.commissions[1].status").isEqualTo("missing")
                .jsonPath("$.data.commissions[1].code").isEqualTo("not-found");

        CommissionQuery query = orchestrator.query.get();
        assertEquals(List.of("q-1", "q-missing"), query.commissionIds());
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
                .uri("/guild-remote/v1/commissions/q-1/blobs/" + DIGEST)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .expectHeader().valueEquals("X-Guild-File-Name", "note.txt")
                .expectHeader().valueEquals("X-Guild-Digest", DIGEST)
                .expectBody(byte[].class)
                .isEqualTo("abc".getBytes(StandardCharsets.UTF_8));

        BlobDownloadQuery query = orchestrator.download.get();
        assertEquals("q-1", query.commissionId());
        assertEquals(DIGEST, query.digest());
    }

    @Test
    void malformedDownloadDigestIsFourHundred() {
        client(new FakeOrchestrator()).get()
                .uri("/guild-remote/v1/commissions/q-1/blobs/not-a-digest")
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
                return Flux.just(new GuildStreamEvent.CommissionReported(
                        "q-1", 1, io.github.hanbernate.guild.api.model.CommissionOutcome.COMPLETED, "done",
                        List.of(new ArtifactRef(0, "out")),
                        List.of(new FileRef(DIGEST, "out.bin", 3)), 1L, false));
            }
        };

        client(withReport).get()
                .uri("/guild-remote/v1/events")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertTrue(body.contains("event:commission.reported"), body);
                    assertTrue(body.contains("\"artifacts\""), body);
                    assertTrue(body.contains("\"file\":0"), body);
                    assertTrue(body.contains("\"description\":\"out\""), body);
                    assertTrue(body.contains("\"files\""), body);
                    assertTrue(body.contains("\"name\":\"out.bin\""), body);
                });
    }

    @Test
    void reportMapsArtifactsAsFileIndexAndDescription() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/commissions/q-1/report")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"round":1,"report":{
                          "outcome":"completed","summary":"done",
                          "artifacts":[{"file":0,"description":"out"}],
                          "files":[{"digest":"sha256:%s","name":"out.bin","bytes":3}]
                        }}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data").isMap();

        ReportCommissionCommand command = orchestrator.report.get();
        assertNotNull(command);
        assertEquals(1, command.artifacts().size());
        assertEquals(0, command.artifacts().get(0).file());
        assertEquals("out", command.artifacts().get(0).description());
        assertEquals(1, command.files().size());
        assertEquals(DIGEST, command.files().get(0).digest());
    }

    @Test
    void reportRejectsArtifactIndexOutsideFiles() {
        client(new FakeOrchestrator()).post()
                .uri("/guild-remote/v1/commissions/q-1/report")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"round":1,"report":{
                          "outcome":"completed","summary":"done",
                          "artifacts":[{"file":1}],
                          "files":[{"digest":"sha256:%s","name":"out.bin","bytes":3}]
                        }}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("request");
    }

    @Test
    void reportRejectsArtifactsOnANonCompletedReport() {
        client(new FakeOrchestrator()).post()
                .uri("/guild-remote/v1/commissions/q-1/report")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"round":1,"report":{
                          "outcome":"ask","summary":"question",
                          "artifacts":[{"file":0}],
                          "files":[{"digest":"sha256:%s","name":"out.bin","bytes":3}]
                        }}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("request");
    }

    @Test
    void orchestratorFailureBecomesOneWireErrorShape() {
        FakeOrchestrator failing = new FakeOrchestrator() {
            @Override
            public Mono<CommissionQueryResult> query(
                    Mono<CommissionQuery> query, Mono<GuildPrincipal> caller) {
                return Mono.error(new GuildException(GuildErrorCode.CONFLICT, "already exists"));
            }
        };

        client(failing).post()
                .uri("/guild-remote/v1/commissions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"commissionIds":["q-1"]}
                        """)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("conflict")
                .jsonPath("$.error").isEqualTo("already exists");
    }

    private static class FakeOrchestrator implements
            GuildNodeOrchestrator,
            GuildCommissionCommandOrchestrator,
            GuildCommissionQueryOrchestrator,
            GuildWorkspaceOrchestrator,
            GuildBlobOrchestrator,
            GuildEventOrchestrator {

        boolean duplicate;
        final AtomicReference<PublishCommissionCommand> publish = new AtomicReference<>();
        final AtomicReference<ReportCommissionCommand> report = new AtomicReference<>();
        final AtomicReference<CommissionQuery> query = new AtomicReference<>();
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
        public Mono<PublishCommissionResult> publish(
                Mono<PublishCommissionCommand> command, Mono<GuildPrincipal> caller) {
            return command.doOnNext(publish::set)
                    .map(value -> new PublishCommissionResult(
                            "q-1", duplicate, List.of("queued"), "hub-dev", "winbox"));
        }

        @Override
        public Mono<CommissionQueryResult> query(
                Mono<CommissionQuery> request, Mono<GuildPrincipal> caller) {
            return request.doOnNext(query::set).map(value -> {
                CommissionView found = new CommissionView();
                found.setCommissionId("q-1");
                found.setStatus(CommissionStatus.IN_PROGRESS);
                found.setRound(1);
                found.setSummary("working");
                found.setArtifacts(List.of(CommissionArtifactView.from(
                        new ArtifactRef(0, "out"))));
                found.setFiles(List.of());
                found.setTitle("Render");
                found.setGroup("render-team");
                found.setAccess(new CommissionAclView("rwx", "r-x", "---"));
                found.setCheckedAt(1L);
                found.setMissing(false);

                List<CommissionView> views = value.commissionIds().stream()
                        .map(id -> id.equals("q-1")
                                ? found
                                : CommissionView.missing(id, "not-found", "gone"))
                        .toList();
                return new CommissionQueryResult(views);
            });
        }

        @Override
        public Mono<Void> report(
                Mono<ReportCommissionCommand> command, Mono<GuildPrincipal> caller) {
            return command.doOnNext(report::set).then();
        }

        @Override
        public Mono<Void> append(
                Mono<AppendCommissionCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.empty();
        }

        @Override
        public Mono<ResumeCommissionResult> resume(
                Mono<ResumeCommissionCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.just(new ResumeCommissionResult(true, true));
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
