package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.api.orchestrator.GuildOrchestrator;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AppendQuestResponse;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CancelQuestResponse;
import io.github.hanbernate.guild.api.web.response.GuildEvent;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestReportedEvent;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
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
        assertEquals(0L, request.getQuestValue());
        request.setQuestValue(null);
        assertEquals(0L, request.getQuestValue());
        request.setQuestValue(1000L);
        assertEquals(1000L, request.getQuestValue());
        assertNull(request.getGroup());
        request.setGroup(" ");
        assertNull(request.getGroup());
        assertEquals("750", request.getAccess().mode());
        assertEquals("rwxr-x---", request.getAccess().symbolic());
        assertTrue(request.getFiles().isEmpty());
    }

    @Test
    void publishRequestRejectsMalformedIdsAndEmptyQuest() {
        PublishQuestRequest request = new PublishQuestRequest();

        assertThrows(IllegalArgumentException.class, () -> request.setQuestId("bad id"));
        assertThrows(IllegalArgumentException.class, () -> request.setQuest(" "));
        assertThrows(IllegalArgumentException.class, () -> request.setWorkspace(" "));
        assertThrows(IllegalArgumentException.class, () -> request.setGroup("bad group"));
        assertThrows(IllegalArgumentException.class, () -> request.setQuestValue(-1L));

        FileDescriptor file = new FileDescriptor();
        assertThrows(IllegalArgumentException.class, () -> file.setDigest("sha256:ABC"));
        assertThrows(IllegalArgumentException.class, () -> file.setName(" "));
        assertThrows(IllegalArgumentException.class, () -> file.setBytes(-1));
    }

    @Test
    void questAccessParsesChmodModes() {
        assertEquals("750", QuestAccess.fromMode("750").mode());
        assertEquals("rwxr-x---", QuestAccess.fromMode("0750").symbolic());
        assertEquals("rwxr-x---", QuestAccess.fromMode("rwxr-x---").symbolic());
        assertTrue(QuestAccess.default750().allows("owner", 'w'));
        assertTrue(QuestAccess.default750().allows("group", 'x'));
        assertFalse(QuestAccess.default750().allows("group", 'w'));
        assertFalse(QuestAccess.default750().allows("other", 'r'));
        assertThrows(IllegalArgumentException.class, () -> QuestAccess.fromMode("888"));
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
    void questStatusSupportsMissingItems() {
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
    void questQueryLimitAndIdsAreBounded() {
        QuestsQueryRequest request = new QuestsQueryRequest();
        assertThrows(IllegalArgumentException.class, () -> request.setLimit(201));

        List<String> tooMany = java.util.stream.IntStream.range(0, 201)
                .mapToObj(i -> "q-" + i)
                .toList();
        assertThrows(IllegalArgumentException.class, () -> request.setQuestIds(tooMany));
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
        assertTrue(GuildControlApi.class
                .getMethod("publishQuest", PublishQuestRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("queryQuests", QuestsQueryRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(PublishQuestRequest.class.isAnnotationPresent(Schema.class));
        assertEquals(10, java.util.Arrays.stream(GuildControlApi.class.getMethods())
                .filter(method -> method.isAnnotationPresent(GetMapping.class)
                        || method.isAnnotationPresent(PostMapping.class))
                .count());
    }

    @Test
    void orchestratorContractIsImplementableByAnEdition() {
        GuildOrchestrator orchestrator = new FakeOrchestrator();

        assertNotNull(orchestrator.availableNodes(new GuildPrincipal("hub", "Hub"), new AvailableNodesRequest()));
        assertNotNull(orchestrator.query(new GuildPrincipal("hub", "Hub"), new QuestsQueryRequest()));
        assertNotNull(orchestrator.events(new GuildPrincipal("hub", "Hub"), null));
    }

    private static final class FakeOrchestrator implements GuildOrchestrator {

        @Override
        public Mono<AvailableNodesResponse> availableNodes(
                GuildPrincipal caller, AvailableNodesRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<PublishQuestResponse> publish(GuildPrincipal caller, PublishQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<QuestsQueryResponse> query(GuildPrincipal caller, QuestsQueryRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<QuestStatusResponse> status(GuildPrincipal caller, String questId, String sessionId) {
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
