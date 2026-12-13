package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.api.orchestrator.GuildOrchestrator;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.BatchStatusRequest;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.request.ModelSelection;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.request.StatusQuery;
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
import io.github.hanbernate.guild.api.web.response.QuestReportedEvent;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.response.ReadyEvent;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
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
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildControlContractTest {

    @Test
    void publishRequestAppliesDefaults() {
        PublishQuestRequest request = new PublishQuestRequest();
        request.setQuestId("q-1a2b3c4d");
        request.setWorkspace("winbox/6b0e6f0e");
        request.setQuest("render the third shot");

        assertEquals(1, request.getProtocol());
        assertEquals("review", request.getMode());
        assertEquals(QuestMode.REVIEW, request.modeValue());
        assertTrue(request.getFiles().isEmpty());
    }

    @Test
    void publishRequestRejectsMalformedIdsAndEmptyQuest() {
        PublishQuestRequest request = new PublishQuestRequest();

        assertThrows(IllegalArgumentException.class, () -> request.setQuestId("bad id"));
        assertThrows(IllegalArgumentException.class, () -> request.setQuest(" "));
        assertThrows(IllegalArgumentException.class, () -> request.setWorkspace(" "));

        FileDescriptor file = new FileDescriptor();
        assertThrows(IllegalArgumentException.class, () -> file.setDigest("sha256:ABC"));
        assertThrows(IllegalArgumentException.class, () -> file.setName(" "));
        assertThrows(IllegalArgumentException.class, () -> file.setBytes(-1));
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
        ModelSelection selection = new ModelSelection();
        selection.setProvider("opencode-go");
        selection.setModel("deepseek-v4.1-flash");
        selection.setReasoning_effort("high");
        selection.validate();

        assertEquals("high", selection.getReasoning_effort());

        ModelSelection providerOnly = new ModelSelection();
        providerOnly.setProvider("opencode-go");
        assertThrows(IllegalArgumentException.class, providerOnly::validate);

        ModelSelection effortOnly = new ModelSelection();
        effortOnly.setReasoning_effort("high");
        assertThrows(IllegalArgumentException.class, effortOnly::validate);
    }

    @Test
    void batchStatusSupportsMissingItems() {
        QuestStatusResponse missing = QuestStatusResponse.missing("q-1", "not-found", "gone");

        assertFalse(missing.isOk());
        assertEquals("missing", missing.getStatus());
        assertNull(missing.statusValue());

        QuestStatusResponse completed = new QuestStatusResponse();
        completed.setQuestId("q-2");
        completed.setSessionId("session-1");
        completed.setStatus("completed");
        completed.setRound(2);
        completed.setSummary("done");
        completed.setOutcome("completed");
        completed.setTitle("title");
        completed.setCheckedAt(1_760_000_000_000L);

        assertEquals(QuestStatus.COMPLETED, completed.statusValue());
    }

    @Test
    void batchLimitIsEnforced() {
        List<StatusQuery> tooMany = IntStream.range(0, 201)
                .mapToObj(i -> {
                    StatusQuery query = new StatusQuery();
                    query.setQuestId("q-" + i);
                    return query;
                })
                .toList();

        BatchStatusRequest request = new BatchStatusRequest();
        assertThrows(IllegalArgumentException.class, () -> request.setQuests(tooMany));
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
        ReadyEvent ready = new ReadyEvent();
        NodeRef node = new NodeRef();
        node.setId("guild-hub");
        node.setName("Hub");
        ready.setNode(node);

        QuestReportedEvent reported = new QuestReportedEvent();
        reported.setQuestId("q-1");
        reported.setSessionId("session-1");
        reported.setRound(1);
        reported.setStatus("completed");
        reported.setSummary("done");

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
