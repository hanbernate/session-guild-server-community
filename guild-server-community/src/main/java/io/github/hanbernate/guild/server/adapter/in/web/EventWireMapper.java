package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.response.Client;
import io.github.hanbernate.guild.api.web.response.GuildInfo;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.CommissionReport;
import io.github.hanbernate.guild.api.web.response.CommissionRound;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionResumedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import org.springframework.stereotype.Component;

import java.util.List;

/** Maps orchestration events to the wire SSE payloads; no reverse mapping exists. */
@Component
public class EventWireMapper {

    public GuildEvent toWire(GuildStreamEvent event) {
        return switch (event) {
            case GuildStreamEvent.Ready ready -> ready(ready);
            case GuildStreamEvent.CommissionAssigned assigned -> assigned(assigned);
            case GuildStreamEvent.CommissionAppended appended -> appended(appended);
            case GuildStreamEvent.CommissionResumed resumed -> resumed(resumed);
            case GuildStreamEvent.BlobUploaded uploaded -> uploaded(uploaded);
            case GuildStreamEvent.CommissionReported reported -> reported(reported);
        };
    }

    private GuildEvent ready(GuildStreamEvent.Ready event) {
        NodeRef node = new NodeRef();
        node.setId(event.nodeId());
        node.setName(event.nodeName() == null || event.nodeName().isBlank()
                ? event.nodeId()
                : event.nodeName());
        ReadyEvent ready = new ReadyEvent();
        ready.setNode(node);
        ready.setDescription(event.description());
        return ready;
    }

    private GuildEvent assigned(GuildStreamEvent.CommissionAssigned event) {
        CommissionAssignedEvent assigned = new CommissionAssignedEvent();
        assigned.setCommissionId(event.commissionId());
        assigned.setNodeId(event.nodeId());
        assigned.setWorkspaceId(event.workspaceId());
        assigned.setTitle(event.title());
        assigned.setCommission(event.commission());
        assigned.setCommissionValue(event.commissionValue());
        assigned.setGroup(event.groupId());
        assigned.setAccess(event.access().mode());
        assigned.setSandboxPermission(event.sandboxPermission());
        assigned.setClient(toClient(event.client()));
        assigned.setGuild(toGuild(event.guild()));
        assigned.setFiles(toDescriptors(event.files()));
        return assigned;
    }

    private GuildEvent appended(GuildStreamEvent.CommissionAppended event) {
        CommissionAppendedEvent appended = new CommissionAppendedEvent();
        appended.setCommissionId(event.commissionId());
        appended.setMessage(event.message());
        appended.setRound(event.round());
        appended.setFiles(toDescriptors(event.files()));
        return appended;
    }

    private GuildEvent resumed(GuildStreamEvent.CommissionResumed event) {
        CommissionResumedEvent resumed = new CommissionResumedEvent();
        resumed.setCommissionId(event.commissionId());
        return resumed;
    }

    private GuildEvent uploaded(GuildStreamEvent.BlobUploaded event) {
        BlobUploadedEvent uploaded = new BlobUploadedEvent();
        uploaded.setDigest(event.digest());
        uploaded.setName(event.name());
        uploaded.setBytes(event.bytes());
        return uploaded;
    }

    private GuildEvent reported(GuildStreamEvent.CommissionReported event) {
        CommissionReport report = new CommissionReport();
        report.setOutcome(ReportOutcome.fromWire(event.outcome().wireValue()));
        report.setSummary(event.summary());
        report.setArtifacts(toArtifacts(event.artifacts()));
        report.setFiles(toDescriptors(event.files()));
        report.setTruncated(event.truncated());

        CommissionRound currentRound = new CommissionRound();
        currentRound.setRound(event.round());
        currentRound.setLatestReport(report);

        CommissionReportedEvent reported = new CommissionReportedEvent();
        reported.setCommissionId(event.commissionId());
        reported.setCurrentRound(currentRound);
        return reported;
    }

    public Client toClient(CommissionClient client) {
        Client wire = new Client();
        wire.setNodeId(client.nodeId());
        wire.setNodeName(client.nodeName());
        wire.setDescription(client.description());
        wire.setSessionId(client.sessionId());
        wire.setTitle(client.title());
        return wire;
    }

    public GuildInfo toGuild(HubInfo guild) {
        GuildInfo wire = new GuildInfo();
        wire.setNodeId(guild.nodeId());
        wire.setNodeName(guild.nodeName() == null || guild.nodeName().isBlank()
                ? guild.nodeId()
                : guild.nodeName());
        wire.setDescription(guild.description());
        return wire;
    }

    public List<FileDescriptor> toDescriptors(List<FileRef> files) {
        return files.stream().map(file -> {
            FileDescriptor descriptor = new FileDescriptor();
            descriptor.setDigest(file.digest());
            descriptor.setName(file.name());
            descriptor.setBytes(file.bytes());
            return descriptor;
        }).toList();
    }

    public List<Artifact> toArtifacts(List<ArtifactRef> artifacts) {
        return artifacts.stream().map(artifact -> {
            Artifact wire = new Artifact();
            wire.setFile(artifact.file());
            wire.setDescription(artifact.description());
            return wire;
        }).toList();
    }
}
