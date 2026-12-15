package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.server.domain.model.QuestClient;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.QuestAccess;
import io.github.hanbernate.guild.api.web.request.Client;
import io.github.hanbernate.guild.api.web.request.GuildInfo;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.QuestResumedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import org.springframework.stereotype.Component;

import java.util.List;

/** Maps orchestration events to the wire SSE payloads; no reverse mapping exists. */
@Component
public class EventWireMapper {

    public GuildEvent toWire(GuildStreamEvent event) {
        return switch (event) {
            case GuildStreamEvent.Ready ready -> ready(ready);
            case GuildStreamEvent.QuestAssigned assigned -> assigned(assigned);
            case GuildStreamEvent.QuestAppended appended -> appended(appended);
            case GuildStreamEvent.QuestResumed resumed -> resumed(resumed);
            case GuildStreamEvent.BlobUploaded uploaded -> uploaded(uploaded);
            case GuildStreamEvent.QuestReported reported -> reported(reported);
        };
    }

    private GuildEvent ready(GuildStreamEvent.Ready event) {
        NodeRef node = new NodeRef();
        node.setId(event.nodeId());
        node.setName(event.nodeName());
        ReadyEvent ready = new ReadyEvent();
        ready.setNode(node);
        ready.setDescription(event.description());
        return ready;
    }

    private GuildEvent assigned(GuildStreamEvent.QuestAssigned event) {
        QuestAssignedEvent assigned = new QuestAssignedEvent();
        assigned.setQuestId(event.questId());
        assigned.setWorkspace(GuildIds.workspaceId(
                event.workspace().nodeId(), event.workspace().remoteId()));
        assigned.setTitle(event.title());
        assigned.setQuest(event.quest());
        assigned.setQuestValue(event.questValue());
        assigned.setGroup(event.groupId());
        assigned.setAccess(toAccess(event.access()));
        assigned.setSandboxPermission(event.sandboxPermission());
        assigned.setClient(toClient(event.client()));
        assigned.setGuild(toGuild(event.guild()));
        assigned.setFiles(toDescriptors(event.files()));
        return assigned;
    }

    private GuildEvent appended(GuildStreamEvent.QuestAppended event) {
        QuestAppendedEvent appended = new QuestAppendedEvent();
        appended.setQuestId(event.questId());
        appended.setMessage(event.message());
        appended.setRound(event.round());
        appended.setFiles(toDescriptors(event.files()));
        return appended;
    }

    private GuildEvent resumed(GuildStreamEvent.QuestResumed event) {
        QuestResumedEvent resumed = new QuestResumedEvent();
        resumed.setQuestId(event.questId());
        return resumed;
    }

    private GuildEvent uploaded(GuildStreamEvent.BlobUploaded event) {
        BlobUploadedEvent uploaded = new BlobUploadedEvent();
        uploaded.setDigest(event.digest());
        uploaded.setName(event.name());
        uploaded.setBytes(event.bytes());
        return uploaded;
    }

    private GuildEvent reported(GuildStreamEvent.QuestReported event) {
        QuestReportedEvent reported = new QuestReportedEvent();
        reported.setQuestId(event.questId());
        reported.setRound(event.round());
        reported.setStatus(event.outcome().wireValue());
        reported.setOutcome(event.outcome().wireValue());
        reported.setSummary(event.summary());
        reported.setArtifacts(toArtifacts(event.artifacts()));
        reported.setFiles(toDescriptors(event.files()));
        reported.setReportedAt(event.reportedAt());
        reported.setTruncated(event.truncated());
        return reported;
    }

    public QuestAccess toAccess(QuestAcl acl) {
        if (acl == null) {
            return QuestAccess.default750();
        }
        QuestAccess access = new QuestAccess();
        access.setOwner(acl.owner());
        access.setGroup(acl.group());
        access.setOther(acl.other());
        return access;
    }

    public Client toClient(QuestClient client) {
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
        wire.setNodeName(guild.nodeName());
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
            wire.setPath(artifact.path());
            wire.setDescription(artifact.description());
            wire.setExists(artifact.exists());
            wire.setBytes(artifact.bytes());
            wire.setIsDirectory(artifact.directory());
            return wire;
        }).toList();
    }
}
