package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionResumedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The SSE downlink mapper: every {@link GuildStreamEvent} becomes exactly one
 * wire event with the frozen {@code data} shape. Event names can only be
 * added, never replaced.
 */
class EventWireMapperTest {

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    private final EventWireMapper mapper = new EventWireMapper();

    @Test
    void readyCarriesTheNodeAndFallsBackToTheNodeId() {
        ReadyEvent ready = (ReadyEvent) mapper.toWire(
                new GuildStreamEvent.Ready("guild-hub", "Hub", "Community"));

        assertEquals("ready", ready.eventName());
        assertEquals("guild-hub", ready.getNode().getId());
        assertEquals("Hub", ready.getNode().getName());
        assertEquals("Community", ready.getDescription());

        ReadyEvent anonymous = (ReadyEvent) mapper.toWire(
                new GuildStreamEvent.Ready("guild-hub", "  ", null));
        assertEquals("guild-hub", anonymous.getNode().getName());
        assertNull(anonymous.getDescription());
    }

    @Test
    void assignedCarriesTargetAclClientGuildAndFiles() {
        CommissionAssignedEvent assigned = (CommissionAssignedEvent) mapper.toWire(
                new GuildStreamEvent.CommissionAssigned(
                        "q-1",
                        "winbox",
                        "abc",
                        "补一版渲染脚本",
                        "render the third shot",
                        1000L,
                        "render-team",
                        CommissionAcl.fromMode("750"),
                        "workspace-write",
                        new CommissionClient("hub-dev", "Dev box", "dev", "s1", "发起会话"),
                        new HubInfo("guild-hub", "Hub", "Community"),
                        List.of(new FileRef(DIGEST, "frame.exr", 1048576))));

        assertEquals("commission.assigned", assigned.eventName());
        assertEquals("q-1", assigned.getCommissionId());
        assertEquals("winbox", assigned.getNodeId());
        assertEquals("abc", assigned.getWorkspaceId());
        assertEquals("补一版渲染脚本", assigned.getTitle());
        assertEquals("render the third shot", assigned.getCommission());
        assertEquals(Long.valueOf(1000L), assigned.getCommissionValue());
        assertEquals("render-team", assigned.getGroup());
        // The plugin only ever sees the three-octal-digit mode.
        assertEquals("750", assigned.getAccess());
        assertEquals("workspace-write", assigned.getSandboxPermission());
        assertEquals("hub-dev", assigned.getClient().getNodeId());
        assertEquals("Dev box", assigned.getClient().getNodeName());
        assertEquals("s1", assigned.getClient().getSessionId());
        assertEquals("guild-hub", assigned.getGuild().getNodeId());
        assertEquals(1, assigned.getFiles().size());
        assertEquals(DIGEST, assigned.getFiles().get(0).getDigest());
        assertEquals("frame.exr", assigned.getFiles().get(0).getName());
        assertEquals(1048576, assigned.getFiles().get(0).getBytes());
    }

    @Test
    void appendedCarriesMessageRoundAndFiles() {
        CommissionAppendedEvent appended = (CommissionAppendedEvent) mapper.toWire(
                new GuildStreamEvent.CommissionAppended(
                        "q-1", "继续，把第 3 版也渲出来", 2,
                        List.of(new FileRef(DIGEST, "note.txt", 3))));

        assertEquals("commission.appended", appended.eventName());
        assertEquals("q-1", appended.getCommissionId());
        assertEquals("继续，把第 3 版也渲出来", appended.getMessage());
        assertEquals(Integer.valueOf(2), appended.getRound());
        assertEquals(DIGEST, appended.getFiles().get(0).getDigest());
    }

    @Test
    void resumedOnlyCarriesTheCommissionId() {
        CommissionResumedEvent resumed = (CommissionResumedEvent) mapper.toWire(
                new GuildStreamEvent.CommissionResumed("q-1"));

        assertEquals("commission.resumed", resumed.eventName());
        assertEquals("q-1", resumed.getCommissionId());
    }

    @Test
    void uploadedCarriesTheContentAddressedDescriptor() {
        BlobUploadedEvent uploaded = (BlobUploadedEvent) mapper.toWire(
                new GuildStreamEvent.BlobUploaded(DIGEST, "frame.exr", 1048576));

        assertEquals("blob.uploaded", uploaded.eventName());
        assertEquals(DIGEST, uploaded.getDigest());
        assertEquals("frame.exr", uploaded.getName());
        assertEquals(1048576, uploaded.getBytes());
    }

    @Test
    void reportedCarriesTheRoundSnapshotWithArtifactsFilesAndTruncation() {
        CommissionReportedEvent reported = (CommissionReportedEvent) mapper.toWire(
                new GuildStreamEvent.CommissionReported(
                        "q-1",
                        2,
                        CommissionOutcome.DECLINED,
                        "改投别的节点",
                        List.of(new ArtifactRef(0, "主画面输出")),
                        List.of(new FileRef(DIGEST, "frame.exr", 42)),
                        1_760_000_000_000L,
                        true));

        assertEquals("commission.reported", reported.eventName());
        assertEquals("q-1", reported.getCommissionId());
        assertEquals(2, reported.getCurrentRound().getRound());
        assertEquals(io.github.hanbernate.guild.api.model.ReportOutcome.DECLINED,
                reported.getCurrentRound().getLatestReport().getOutcome());
        assertEquals("改投别的节点",
                reported.getCurrentRound().getLatestReport().getSummary());
        assertEquals(0,
                reported.getCurrentRound().getLatestReport().getArtifacts().get(0).getFile());
        assertEquals("主画面输出",
                reported.getCurrentRound().getLatestReport().getArtifacts().get(0).getDescription());
        assertEquals(DIGEST,
                reported.getCurrentRound().getLatestReport().getFiles().get(0).getDigest());
        assertTrue(reported.getCurrentRound().getLatestReport().getTruncated());
    }
}
