package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.api.orchestrator.GuildOrchestrator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildControlContractTest {

    @Test
    void publishRequestAppliesDefaultsAndFreezesFiles() {
        PublishQuestRequest request = new PublishQuestRequest(
                null,
                "q-1a2b3c4d",
                "winbox/6b0e6f0e",
                null,
                "render the third shot",
                null,
                null,
                null,
                null,
                null,
                null
        );

        assertEquals(1, request.protocol());
        assertEquals("review", request.mode());
        assertEquals(QuestMode.REVIEW, request.modeValue());
        assertTrue(request.files().isEmpty());
        assertThrows(UnsupportedOperationException.class,
                () -> request.files().add(new FileDescriptor("sha256:" + "a".repeat(64), "x", 1)));
    }

    @Test
    void publishRequestRejectsMalformedIdsAndEmptyQuest() {
        assertThrows(IllegalArgumentException.class,
                () -> new PublishQuestRequest(1, "bad id", "winbox/abc", null, "x", null, null, null, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new PublishQuestRequest(1, "q-1", "winbox/abc", null, " ", null, null, null, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new FileDescriptor("sha256:ABC", "x", 1));
    }

    @Test
    void workspaceKeyRoundTrips() {
        String id = GuildIds.workspaceId("winbox", "6b0e6f0e");

        assertEquals("winbox/6b0e6f0e", id);
        assertEquals("winbox", GuildIds.parseWorkspaceId(id).nodeId());
        assertEquals("6b0e6f0e", GuildIds.parseWorkspaceId(id).remoteId());
        assertThrows(IllegalArgumentException.class, () -> GuildIds.parseWorkspaceId("winbox/abc/extra"));
    }

    @Test
    void modelSelectionRequiresAProviderModelPair() {
        ModelSelection selection = new ModelSelection("opencode-go", "deepseek-v4.1-flash", "high");

        assertEquals("high", selection.reasoning_effort());
        assertEquals("high", selection.reasoningEffort());
        assertThrows(IllegalArgumentException.class,
                () -> new ModelSelection("opencode-go", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new ModelSelection(null, null, "high"));
    }

    @Test
    void batchStatusSupportsMissingItems() {
        QuestStatusResponse missing = QuestStatusResponse.missing("q-1", "not-found", "gone");

        assertFalse(missing.ok());
        assertEquals("missing", missing.status());
        assertNull(missing.statusValue());

        QuestStatusResponse completed = new QuestStatusResponse(
                true, 1, "q-2", "session-1", "completed", 2,
                "done", "completed", List.of(), List.of(), "title",
                false, false, false, 1_760_000_000_000L, false, null, null, null
        );
        assertEquals(QuestStatus.COMPLETED, completed.statusValue());
    }

    @Test
    void batchLimitIsEnforced() {
        List<StatusQuery> tooMany = java.util.stream.IntStream.range(0, 201)
                .mapToObj(i -> new StatusQuery("q-" + i, null))
                .toList();

        assertThrows(IllegalArgumentException.class, () -> new BatchStatusRequest(tooMany));
    }

    @Test
    void errorCodesKeepTheirWireAndHttpMapping() {
        assertEquals("conflict", GuildErrorCode.CONFLICT.wireCode());
        assertEquals(409, GuildErrorCode.CONFLICT.httpStatus());
        assertTrue(GuildErrorCode.CONFLICT.terminal());
        assertFalse(GuildErrorCode.TIMEOUT.terminal());
        assertEquals(GuildErrorCode.NOT_FOUND, GuildErrorCode.fromWire("not-found").orElseThrow());
        assertTrue(GuildErrorCode.fromWire("unknown").isEmpty());
    }

    @Test
    void eventsExposeTheirSseNames() {
        ReadyEvent ready = new ReadyEvent(1, new NodeRef("guild-hub", "Hub"), null);
        QuestReportedEvent reported = new QuestReportedEvent(
                null, "q-1", "session-1", 1, "completed", "completed",
                "done", List.of(), List.of(), 1L, false
        );

        assertEquals(GuildEventType.READY.wireValue(), ready.eventName());
        assertEquals(GuildEventType.QUEST_REPORTED.wireValue(), reported.eventName());
    }

    @Test
    void httpContractCarriesSwaggerMetadata() throws Exception {
        assertTrue(GuildControlApi.class.isAnnotationPresent(Tag.class));
        assertTrue(GuildControlApi.class.isAnnotationPresent(SecurityScheme.class));
        assertTrue(GuildControlApi.class.getMethod("getIdentity").isAnnotationPresent(Operation.class));
        assertTrue(GuildControlApi.class
                .getMethod("publishQuest", PublishQuestRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(PublishQuestRequest.class.isAnnotationPresent(Schema.class));
        assertEquals(12, java.util.Arrays.stream(GuildControlApi.class.getMethods())
                .filter(method -> method.isAnnotationPresent(GetMapping.class)
                        || method.isAnnotationPresent(PostMapping.class))
                .count());
    }

    @Test
    void orchestratorContractIsImplementableByAnEdition() {
        GuildOrchestrator orchestrator = new FakeOrchestrator();

        assertNotNull(orchestrator.identity());
        assertNotNull(orchestrator.events(new GuildPrincipal("hub", "Hub"), null));
    }

    private static final class FakeOrchestrator implements GuildOrchestrator {

        @Override
        public Mono<IdentityResponse> identity() {
            return Mono.empty();
        }

        @Override
        public Mono<HealthResponse> health(GuildPrincipal caller) {
            return Mono.empty();
        }

        @Override
        public Mono<ListWorkspacesResponse> listWorkspaces(GuildPrincipal caller, String nodeIdFilter) {
            return Mono.empty();
        }

        @Override
        public Mono<PublishQuestResponse> publish(GuildPrincipal caller, PublishQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<QuestStatusResponse> status(GuildPrincipal caller, String questId, String sessionId) {
            return Mono.empty();
        }

        @Override
        public Mono<BatchStatusResponse> batchStatus(GuildPrincipal caller, BatchStatusRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<AppendQuestResponse> append(
                GuildPrincipal caller, String questId, AppendQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<ResumeQuestResponse> resume(
                GuildPrincipal caller, String questId, ResumeQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<CancelQuestResponse> cancel(
                GuildPrincipal caller, String questId, CancelQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<BlobUploadResponse> upload(
                GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
            return Mono.empty();
        }

        @Override
        public Mono<BlobContent> download(GuildPrincipal caller, String digest) {
            return Mono.empty();
        }

        @Override
        public Flux<GuildEvent> events(GuildPrincipal caller, String lastEventId) {
            return Flux.empty();
        }
    }
}
