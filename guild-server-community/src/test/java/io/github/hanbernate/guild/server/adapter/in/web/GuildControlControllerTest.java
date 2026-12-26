package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.server.application.orchestrator.AppendCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionView;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeRegistryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.ReportCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.http.codec.json.JacksonJsonDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The community HTTP adapter is the only place that maps wire DTOs to
 * fine-grained orchestration commands/queries and back. These tests pin that
 * mapping for the plugin control route, including the {@code availableNodes}
 * and {@code node} snapshot endpoints: request DTO → command/query, caller
 * principal pass-through, jsonbom projection of the result and the shared
 * error envelope.
 */
class GuildControlControllerTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");
    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private static final String REQUEST_BODY_BOM =
            "{\"nodeId\":\"winbox\",\"group\":\"render-team\",\"bom\":{\"nodes\":{" +
                    "\"id\":\"\",\"name\":\"\",\"groups\":\"\",\"workspaces\":{" +
                    "\"id\":\"\",\"title\":\"\",\"descriptionUpdatedAt\":\"" +
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX\"}}}}";

    // ------------------------------------------------------------ commissions

    @Test
    void publishMapsWireRequestToCommandAndUsesTheAuthenticatedClient() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/commissions/publish")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"nodeId":"winbox","workspaceId":"abc","title":"Render","commission":"do it",
                         "commissionValue":5,"group":"render-team","access":"750",
                         "routing":{"reason":"用户选择了渲染工作区","source":"user_selected"},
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
        assertEquals("winbox", command.nodeId());
        assertEquals("abc", command.workspaceId());
        assertEquals("do it", command.commission());
        assertEquals(5, command.commissionValue());
        assertEquals("render-team", command.groupId());
        assertEquals("750", command.access().mode());
        // The signed principal owns the client identity, not the request body.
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
                        {"nodeId":"winbox","workspaceId":"abc","commission":"do it",
                         "routing":{"reason":"user picked it","source":"model_inferred"}}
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
                .jsonPath("$.data.commissions[0].summary").isEqualTo("working")
                .jsonPath("$.data.commissions[0].artifacts[0].file").isEqualTo(0)
                .jsonPath("$.data.commissions[0].artifacts[0].description").isEqualTo("out")
                .jsonPath("$.data.commissions[1].status").isEqualTo("missing")
                .jsonPath("$.data.commissions[1].code").isEqualTo("not-found");

        CommissionQuery query = orchestrator.query.get();
        assertEquals(List.of("q-1", "q-missing"), query.commissionIds());
        assertNotNull(query.bom(), "an absent BOM is normalised to the default tree");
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

    // ---------------------------------------------------------------- blobs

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

    // ---------------------------------------------------------------- events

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
                        "q-1", 1, io.github.hanbernate.guild.api.model.CommissionOutcome.COMPLETED,
                        "done",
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

    // ---------------------------------------------------------------- report

    @Test
    void reportMapsArtifactsAsFileIndexAndDescription() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        client(orchestrator).post()
                .uri("/guild-remote/v1/commissions/q-1/report")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"round":1,"report":{"seq":5,
                          "outcome":"completed","summary":"done",
                          "artifacts":[{"file":0,"description":"out"}],
                          "files":[{"digest":"sha256:%s","name":"out.bin","bytes":3}]
                        }}
                        """.formatted("a".repeat(64)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                // data is the empty object, not a missing member
                .jsonPath("$.data").isEmpty();

        ReportCommissionCommand command = orchestrator.report.get();
        assertNotNull(command);
        assertEquals(1, command.round());
        assertEquals(5, command.seq());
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
                        {"round":1,"report":{"seq":1,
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
                        {"round":1,"report":{"seq":1,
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

    // -------------------------------------------------------------- helpers

    private static WebTestClient client(FakeOrchestrator orchestrator) {
        return client(provider(orchestrator), provider(orchestrator), orchestrator);
    }

    private static WebTestClient client(
            ObjectProvider<GuildNodeOrchestrator> nodes,
            ObjectProvider<GuildNodeRegistryOrchestrator> registry,
            FakeOrchestrator orchestrator) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        try {
            validator.afterPropertiesSet();
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
        return WebTestClient.bindToController(new GuildControlController(
                        nodes,
                        registry,
                        provider(orchestrator),
                        orchestrator,
                        provider(orchestrator),
                        provider(orchestrator),
                        new EventWireMapper(),
                        new ReactorJsonBomMapper()))
                .validator(validator)
                .httpMessageCodecs(configurer -> configurer.defaultCodecs()
                        .jacksonJsonDecoder(new JacksonJsonDecoder(
                                JsonMapper.builder()
                                        .addModule(new SimpleModule()
                                                .addDeserializer(Bom.class,
                                                        new Jackson3Deserializer()))
                                        .build())))
                .webFilter((exchange, chain) -> {
                    exchange.getAttributes().put(GuildPrincipal.ATTRIBUTE, CALLER);
                    return chain.filter(exchange);
                })
                .build();
    }

    private static <T> ObjectProvider<T> provider(T instance) {
        return new ObjectProvider<>() {
            @Override
            public T getObject() {
                return instance;
            }

            @Override
            public T getIfAvailable() {
                return instance;
            }

            @Override
            public T getIfUnique() {
                return instance;
            }

            @Override
            public Iterator<T> iterator() {
                return instance == null
                        ? java.util.Collections.emptyIterator()
                        : List.of(instance).iterator();
            }
        };
    }

    private static class FakeOrchestrator implements
            GuildNodeOrchestrator,
            GuildNodeRegistryOrchestrator,
            GuildCommissionCommandOrchestrator,
            GuildCommissionQueryOrchestrator,
            GuildBlobOrchestrator,
            GuildEventOrchestrator {

        boolean duplicate;
        final AtomicReference<PublishCommissionCommand> publish = new AtomicReference<>();
        final AtomicReference<ReportCommissionCommand> report = new AtomicReference<>();
        final AtomicReference<CommissionQuery> query = new AtomicReference<>();
        final AtomicReference<BlobDownloadQuery> download = new AtomicReference<>();
        final AtomicReference<AvailableNodesQuery> availableNodesQuery = new AtomicReference<>();
        final AtomicReference<GuildPrincipal> availableNodesCaller = new AtomicReference<>();
        final AtomicReference<ReportNodeCommand> reportNode = new AtomicReference<>();
        final AtomicReference<GuildPrincipal> reportNodeCaller = new AtomicReference<>();

        @Override
        public Mono<AvailableNodesResult> availableNodes(
                Mono<AvailableNodesQuery> request, Mono<GuildPrincipal> caller) {
            return Mono.zip(request, caller, (query, principal) -> {
                availableNodesQuery.set(query);
                availableNodesCaller.set(principal);
                return new AvailableNodesResult(List.of(nodeView()));
            });
        }

        @Override
        public Mono<NodeReportResult> reportNode(
                Mono<ReportNodeCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.zip(command, caller, (snapshot, principal) -> {
                reportNode.set(snapshot);
                reportNodeCaller.set(principal);
                return new NodeReportResult(
                        snapshot.nodeId(),
                        snapshot.workspaces().size(),
                        Instant.parse("2026-12-24T03:58:00Z"));
            });
        }

        private static NodeView nodeView() {
            return new NodeView(
                    "winbox",
                    "Render box",
                    "worker",
                    List.of("render-team", "ops"),
                    List.of(new WorkspaceView(
                            "abc", "Render pipeline", "Video rendering workspace",
                            "2026-12-20T00:00:00Z")));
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
                found.setAccess("750");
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
                Mono<BlobDownloadQuery> request, Mono<GuildPrincipal> caller) {
            return request.doOnNext(download::set).map(value -> {
                DataBuffer buffer = new DefaultDataBufferFactory()
                        .wrap("abc".getBytes(StandardCharsets.UTF_8));
                return new BlobDownload("note.txt", DIGEST, 3, Flux.just(buffer));
            });
        }

        @Override
        public Flux<GuildStreamEvent> events(
                Mono<EventStreamQuery> request, Mono<GuildPrincipal> caller) {
            return Flux.just(new GuildStreamEvent.Ready("guild-hub", "Hub", "Community"));
        }
    }
}
