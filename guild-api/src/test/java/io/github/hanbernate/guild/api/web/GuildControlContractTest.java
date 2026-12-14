package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestResumedEvent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.QuestStatus;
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
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.Quest;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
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
import java.util.Map;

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
        request.setWorkspace("winbox/6b0e6f0e");
        request.setQuest("render the third shot");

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
        Quest missing = Quest.missing("q-1", "not-found", "gone");

        assertEquals("not-found", missing.getCode());
        assertEquals("gone", missing.getError());
        assertEquals("missing", missing.getStatus());
        assertNull(missing.statusValue());

        Quest completed = new Quest();
        completed.setQuestId("q-2");
        completed.setStatus("completed");
        completed.setRound(2);
        completed.setSummary("done");
        completed.setOutcome("completed");
        completed.setTitle("title");
        completed.setCheckedAt(1_760_000_000_000L);

        assertEquals(QuestStatus.COMPLETED, completed.statusValue());
    }

    @Test
    void questQueryIsBoundedByIdList() {
        QuestsQueryRequest request = new QuestsQueryRequest();
        List<String> tooMany = java.util.stream.IntStream.range(0, 201)
                .mapToObj(i -> "q-" + i)
                .toList();
        assertThrows(IllegalArgumentException.class, () -> request.setQuestIds(tooMany));
        assertTrue(request.getQuestIds().isEmpty());
        request.setQuestIds(List.of("q-1", "q-2"));
        assertEquals(List.of("q-1", "q-2"), request.getQuestIds());
        assertThrows(IllegalArgumentException.class, () -> request.setQuestIds(List.of("bad id")));
    }

    @Test
    void availableNodesCarryGroupOnNodeAndFilterByGroup() {
        AvailableNodesRequest request = new AvailableNodesRequest();
        assertNull(request.getGroup());
        request.setGroup(" ");
        assertNull(request.getGroup());
        request.setGroup("render-team");
        assertEquals("render-team", request.getGroup());
        assertThrows(IllegalArgumentException.class, () -> request.setGroup("bad group"));

        AvailableNodesResponse response = new AvailableNodesResponse();
        AvailableNode node = new AvailableNode();
        node.setId("winbox");
        node.setGroups(List.of("render-team", "ops"));
        node.setWorkspaces(List.of(Workspace.of("winbox", "abc", "Render workspace")));
        response.setData(new AvailableNodesResponse.Data(List.of(node)));

        assertTrue(response.ok());
        assertEquals("", response.getCode());
        assertEquals(List.of("render-team", "ops"), response.getData().getNodes().get(0).getGroups());
        Workspace workspace = response.getData().getNodes().get(0).getWorkspaces().get(0);
        assertEquals("winbox/abc", workspace.getId());
        assertEquals("abc", workspace.key().remoteId());
        assertThrows(IllegalArgumentException.class, () -> node.setGroups(List.of("bad group")));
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
        reported.setRound(1);
        reported.setStatus("completed");
        reported.setSummary("done");

        QuestAssignedEvent assigned = new QuestAssignedEvent();
        assigned.setQuestId("q-1");
        assigned.setWorkspace("winbox/abc");
        assigned.setQuest("do it");

        QuestAppendedEvent appended = new QuestAppendedEvent();
        appended.setQuestId("q-1");
        appended.setMessage("go on");
        appended.setRound(2);

        QuestResumedEvent resumed = new QuestResumedEvent();
        resumed.setQuestId("q-1");

        BlobUploadedEvent uploaded = new BlobUploadedEvent();
        uploaded.setDigest("sha256:" + "a".repeat(64));
        uploaded.setName("frame.exr");
        uploaded.setBytes(1024);

        assertEquals(GuildEventType.READY.wireValue(), ready.eventName());
        assertEquals(GuildEventType.QUEST_REPORTED.wireValue(), reported.eventName());
        assertEquals(GuildEventType.QUEST_ASSIGNED.wireValue(), assigned.eventName());
        assertEquals(GuildEventType.QUEST_APPENDED.wireValue(), appended.eventName());
        assertEquals(GuildEventType.QUEST_RESUMED.wireValue(), resumed.eventName());
        assertEquals(GuildEventType.BLOB_UPLOADED.wireValue(), uploaded.eventName());
        assertEquals("quest.assigned", assigned.getType());
    }

    @Test
    void reportRequestAcceptsOnlyReportedOutcomes() {
        ReportQuestRequest request = new ReportQuestRequest();
        request.setRound(2);
        request.setStatus("declined");
        assertEquals(2, request.getRound());

        assertThrows(IllegalArgumentException.class, () -> request.setStatus("cancelled"));
        assertThrows(IllegalArgumentException.class, () -> request.setRound(0));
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
        assertEquals(8, java.util.Arrays.stream(GuildControlApi.class.getMethods())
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
        public Mono<AvailableNodesResponse.Data> availableNodes(
                GuildPrincipal caller, AvailableNodesRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<PublishQuestResponse.Data> publish(
                GuildPrincipal caller, PublishQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<QuestsQueryResponse.Data> query(
                GuildPrincipal caller, QuestsQueryRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<Void> report(
                GuildPrincipal caller, String questId, ReportQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<Void> append(
                GuildPrincipal caller, String questId, AppendQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<ResumeQuestResponse.Data> resume(
                GuildPrincipal caller, String questId, ResumeQuestRequest request) {
            return Mono.empty();
        }

        @Override
        public Mono<BlobUploadResponse.Data> upload(
                GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
            return Mono.empty();
        }

        @Override
        public Flux<GuildEvent> events(GuildPrincipal caller, String lastEventId) {
            return Flux.empty();
        }
    }
}
