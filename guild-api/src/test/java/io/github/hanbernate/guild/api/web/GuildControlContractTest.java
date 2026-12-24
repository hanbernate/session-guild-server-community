package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionResumedEvent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.Acceptance;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.guild.api.web.request.AppendCommissionRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishCommissionRequest;
import io.github.hanbernate.guild.api.web.request.CommissionsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportCommissionRequest;
import io.github.hanbernate.guild.api.web.request.ResumeCommissionRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import io.github.hanbernate.guild.api.web.request.WorkspaceRegistrationRequest;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.PublishCommissionResponse;
import io.github.hanbernate.guild.api.web.response.Commission;
import io.github.hanbernate.guild.api.web.response.CommissionReport;
import io.github.hanbernate.guild.api.web.response.CommissionRound;
import io.github.hanbernate.guild.api.web.response.CommissionRuntime;
import io.github.hanbernate.guild.api.web.response.CommissionsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeCommissionResponse;
import io.github.hanbernate.guild.api.web.response.WorkspaceRegistrationResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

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
        PublishCommissionRequest request = new PublishCommissionRequest();
        request.setNode("winbox");
        request.setWorkspace("6b0e6f0e");
        request.setCommission("render the third shot");

        assertEquals(0L, request.getCommissionValue());
        request.setCommissionValue(null);
        assertEquals(0L, request.getCommissionValue());
        request.setCommissionValue(1000L);
        assertEquals(1000L, request.getCommissionValue());
        assertNull(request.getGroup());
        request.setGroup(" ");
        assertNull(request.getGroup());
        assertEquals("750", request.getAccess().mode());
        assertEquals("rwxr-x---", request.getAccess().symbolic());
        assertTrue(request.getFiles().isEmpty());
    }

    @Test
    void publishRequestRejectsMalformedIdsAndEmptyCommission() {
        PublishCommissionRequest request = new PublishCommissionRequest();

        assertThrows(IllegalArgumentException.class, () -> request.setCommission(" "));
        assertThrows(IllegalArgumentException.class, () -> request.setNode("bad node"));
        assertThrows(IllegalArgumentException.class, () -> request.setWorkspace(" "));
        assertThrows(IllegalArgumentException.class, () -> request.setWorkspace("winbox/6b0e6f0e"));
        assertThrows(IllegalArgumentException.class, () -> request.setGroup("bad group"));
        assertThrows(IllegalArgumentException.class, () -> request.setCommissionValue(-1L));

        FileDescriptor file = new FileDescriptor();
        assertThrows(IllegalArgumentException.class, () -> file.setDigest("sha256:ABC"));
        assertThrows(IllegalArgumentException.class, () -> file.setName(" "));
        assertThrows(IllegalArgumentException.class, () -> file.setBytes(-1));
    }

    @Test
    void commissionAccessParsesChmodModes() {
        assertEquals("750", CommissionAccess.fromMode("750").mode());
        assertEquals("rwxr-x---", CommissionAccess.fromMode("0750").symbolic());
        assertEquals("rwxr-x---", CommissionAccess.fromMode("rwxr-x---").symbolic());
        assertTrue(CommissionAccess.default750().allows("owner", 'w'));
        assertTrue(CommissionAccess.default750().allows("group", 'x'));
        assertFalse(CommissionAccess.default750().allows("group", 'w'));
        assertFalse(CommissionAccess.default750().allows("other", 'r'));
        assertThrows(IllegalArgumentException.class, () -> CommissionAccess.fromMode("888"));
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
    void commissionStatusSupportsMissingItems() {
        Commission missing = Commission.missing("q-1", "not-found", "gone");

        assertEquals("not-found", missing.getCode());
        assertEquals("gone", missing.getError());
        assertEquals(CommissionStatus.MISSING, missing.getStatus());
        assertEquals(CommissionStatus.MISSING, missing.statusValue());

        Commission completed = new Commission();
        completed.setCommissionId("q-2");
        completed.setStatus(CommissionStatus.COMPLETED);
        CommissionRound round = new CommissionRound();
        round.setRound(2);
        round.setAcceptance(Acceptance.ACCEPTED);
        CommissionReport report = new CommissionReport();
        report.setOutcome(ReportOutcome.COMPLETED);
        report.setSummary("done");
        round.setLatestReport(report);
        completed.setCurrentRound(round);
        completed.setTitle("title");
        CommissionRuntime runtime = new CommissionRuntime();
        runtime.setCheckedAt(1_760_000_000_000L);
        completed.setRuntime(runtime);

        assertEquals(CommissionStatus.COMPLETED, completed.statusValue());
        assertEquals("done", completed.getCurrentRound().getLatestReport().getSummary());
        assertEquals(Acceptance.ACCEPTED, completed.getCurrentRound().getAcceptance());
    }

    @Test
    void commissionQueryIsBoundedByIdList() {
        CommissionsQueryRequest request = new CommissionsQueryRequest();
        List<String> tooMany = java.util.stream.IntStream.range(0, 201)
                .mapToObj(i -> "q-" + i)
                .toList();
        assertThrows(IllegalArgumentException.class, () -> request.setCommissionIds(tooMany));
        assertTrue(request.getCommissionIds().isEmpty());
        request.setCommissionIds(List.of("q-1", "q-2"));
        assertEquals(List.of("q-1", "q-2"), request.getCommissionIds());
        assertThrows(IllegalArgumentException.class, () -> request.setCommissionIds(List.of("bad id")));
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

        CommissionReportedEvent reported = new CommissionReportedEvent();
        reported.setCommissionId("q-1");
        CommissionRound reportedRound = new CommissionRound();
        reportedRound.setRound(1);
        CommissionReport reportedReport = new CommissionReport();
        reportedReport.setOutcome(ReportOutcome.COMPLETED);
        reportedReport.setSummary("done");
        reportedRound.setLatestReport(reportedReport);
        reported.setCurrentRound(reportedRound);

        CommissionAssignedEvent assigned = new CommissionAssignedEvent();
        assigned.setCommissionId("q-1");
        assigned.setWorkspace("winbox/abc");
        assigned.setCommission("do it");

        CommissionAppendedEvent appended = new CommissionAppendedEvent();
        appended.setCommissionId("q-1");
        appended.setMessage("go on");
        appended.setRound(2);

        CommissionResumedEvent resumed = new CommissionResumedEvent();
        resumed.setCommissionId("q-1");

        BlobUploadedEvent uploaded = new BlobUploadedEvent();
        uploaded.setDigest("sha256:" + "a".repeat(64));
        uploaded.setName("frame.exr");
        uploaded.setBytes(1024);

        assertEquals(GuildEventType.READY.wireValue(), ready.eventName());
        assertEquals(GuildEventType.COMMISSION_REPORTED.wireValue(), reported.eventName());
        assertEquals(GuildEventType.COMMISSION_ASSIGNED.wireValue(), assigned.eventName());
        assertEquals(GuildEventType.COMMISSION_APPENDED.wireValue(), appended.eventName());
        assertEquals(GuildEventType.COMMISSION_RESUMED.wireValue(), resumed.eventName());
        assertEquals(GuildEventType.BLOB_UPLOADED.wireValue(), uploaded.eventName());
        assertEquals("commission.assigned", assigned.getType());
    }

    @Test
    void artifactIsANonNegativeIndexIntoTheSameReportFiles() {
        Artifact artifact = new Artifact();
        artifact.setFile(0);
        artifact.setDescription("main output");

        assertEquals(0, artifact.getFile());
        assertEquals("main output", artifact.getDescription());
        assertThrows(IllegalArgumentException.class, () -> artifact.setFile(-1));
    }

    @Test
    void reportRequestAcceptsOnlyReportedOutcomes() {
        ReportCommissionRequest request = new ReportCommissionRequest();
        request.setRound(2);
        CommissionReport report = new CommissionReport();
        report.setOutcome(ReportOutcome.DECLINED);
        report.setSummary("no");
        report.setSuggestedWorkspace("winbox/w-audio");
        report.setWorkspaceDescriptionUpdatedAt("2026-12-20T00:00:00.000Z");
        request.setReport(report);
        assertEquals(2, request.getRound());
        assertEquals("winbox/w-audio", request.getReport().getSuggestedWorkspace());
        assertEquals("2026-12-20T00:00:00.000Z",
                request.getReport().getWorkspaceDescriptionUpdatedAt());
        report.setSuggestedWorkspace(" ");
        report.setWorkspaceDescriptionUpdatedAt(" ");
        assertNull(request.getReport().getSuggestedWorkspace());
        assertNull(request.getReport().getWorkspaceDescriptionUpdatedAt());

        assertThrows(IllegalArgumentException.class, () -> ReportOutcome.fromWire("cancelled"));
        assertThrows(IllegalArgumentException.class, () -> request.setRound(0));
    }

    @Test
    void httpContractCarriesSwaggerMetadata() throws Exception {
        assertTrue(GuildControlApi.class.isAnnotationPresent(Tag.class));
        assertTrue(GuildControlApi.class.isAnnotationPresent(SecurityScheme.class));
        assertTrue(GuildControlApi.class
                .getMethod("publishCommission", PublishCommissionRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("queryCommissions", CommissionsQueryRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("registerWorkspaces", WorkspaceRegistrationRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("downloadBlob", String.class, String.class, GuildPrincipal.class)
                .isAnnotationPresent(GetMapping.class));
        assertTrue(PublishCommissionRequest.class.isAnnotationPresent(Schema.class));
        assertEquals(11, java.util.Arrays.stream(GuildControlApi.class.getMethods())
                .filter(method -> method.isAnnotationPresent(GetMapping.class)
                        || method.isAnnotationPresent(PostMapping.class))
                .count());
    }

    @Test
    void workspaceRegistrationIsBoundedAndUnique() {
        WorkspaceRegistrationRequest request = new WorkspaceRegistrationRequest();
        request.setWorkspaces(List.of(
                new WorkspaceDescriptor("abc", "Render", "渲染工作区",
                        "2026-12-20T00:00:00.000Z"),
                new WorkspaceDescriptor("def", " ")));
        assertEquals(2, request.getWorkspaces().size());
        assertEquals("渲染工作区", request.getWorkspaces().get(0).getDescription());
        assertEquals("2026-12-20T00:00:00.000Z",
                request.getWorkspaces().get(0).getDescriptionUpdatedAt());
        assertNull(request.getWorkspaces().get(1).getTitle());

        assertThrows(IllegalArgumentException.class, () -> request.setWorkspaces(List.of(
                new WorkspaceDescriptor("abc", "a"),
                new WorkspaceDescriptor("abc", "b"))));
        assertThrows(IllegalArgumentException.class, () -> new WorkspaceDescriptor("bad id", "x"));
        List<WorkspaceDescriptor> tooMany = java.util.stream.IntStream
                .range(0, WorkspaceRegistrationRequest.MAX_WORKSPACES + 1)
                .mapToObj(i -> new WorkspaceDescriptor("w" + i, null))
                .toList();
        assertThrows(IllegalArgumentException.class, () -> request.setWorkspaces(tooMany));
    }

    @Test
    void principalCarriesTheAuthNonceWithoutChangingTheWire() {
        GuildPrincipal legacy = new GuildPrincipal("hub", "Hub");
        assertNull(legacy.authNonce());

        GuildPrincipal replayKey = new GuildPrincipal("hub", "Hub", "ed25519", "nonce-1");
        assertEquals("nonce-1", replayKey.authNonce());
        assertEquals("ed25519", replayKey.authSource());
    }
}
