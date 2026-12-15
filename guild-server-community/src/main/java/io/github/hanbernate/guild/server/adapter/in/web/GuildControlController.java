package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.server.domain.model.QuestClient;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.server.application.orchestrator.AppendQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildQuestCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildQuestQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.QuestAclView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestFileView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQuery;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.QuestView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistration;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistrationResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.GuildControlApi;
import io.github.hanbernate.guild.api.web.QuestAccess;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceRegistrationRequest;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.ErrorResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.Quest;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.response.RelayInfo;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.guild.api.web.response.WorkspaceRegistrationResponse;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Community edition HTTP adapter.
 *
 * <p>{@code guild-api} contains only the plugin-facing interface, wire DTOs and
 * the fine-grained orchestration contracts. This class depends on those narrow
 * contracts (there is no aggregate orchestrator) and owns every wire mapping:
 * request DTO → command/query, result → response DTO, SSE framing, download
 * headers and error mapping. jsonbom is <b>not</b> applied here: the query
 * orchestrator returns an already-selected result.</p>
 */
@RestController
public class GuildControlController implements GuildControlApi {

    private final GuildNodeOrchestrator nodes;
    private final GuildQuestCommandOrchestrator questCommands;
    private final GuildQuestQueryOrchestrator questQueries;
    private final GuildWorkspaceOrchestrator workspaces;
    private final GuildBlobOrchestrator blobs;
    private final GuildEventOrchestrator events;
    private final EventWireMapper eventMapper;

    public GuildControlController(
            GuildNodeOrchestrator nodes,
            GuildQuestCommandOrchestrator questCommands,
            GuildQuestQueryOrchestrator questQueries,
            GuildWorkspaceOrchestrator workspaces,
            GuildBlobOrchestrator blobs,
            GuildEventOrchestrator events,
            EventWireMapper eventMapper
    ) {
        this.nodes = nodes;
        this.questCommands = questCommands;
        this.questQueries = questQueries;
        this.workspaces = workspaces;
        this.blobs = blobs;
        this.events = events;
        this.eventMapper = eventMapper;
    }

    @Override
    public Mono<AvailableNodesResponse> availableNodes(
            AvailableNodesRequest request, GuildPrincipal caller) {
        AvailableNodesQuery query = new AvailableNodesQuery(
                request == null ? null : request.getNodeId(),
                request == null ? null : request.getGroup(),
                request == null ? null : request.getBom());
        return nodes.availableNodes(Mono.just(query), Mono.just(caller))
                .map(result -> new AvailableNodesResponse(toData(result)));
    }

    @Override
    public Mono<WorkspaceRegistrationResponse> registerWorkspaces(
            WorkspaceRegistrationRequest request, GuildPrincipal caller) {
        RegisterWorkspacesCommand command = request == null ? null : toCommand(request);
        return workspaces.register(Mono.justOrEmpty(command), Mono.just(caller))
                .map(result -> new WorkspaceRegistrationResponse(toData(result)));
    }

    @Override
    public Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
            PublishQuestRequest request, GuildPrincipal caller) {
        return questCommands.publish(
                        Mono.justOrEmpty(request).map(value -> toCommand(value, caller)),
                        Mono.just(caller))
                .map(result -> {
                    boolean replay = result.duplicate();
                    return ResponseEntity.status(replay ? HttpStatus.OK : HttpStatus.CREATED)
                            .body(new PublishQuestResponse(toData(result)));
                });
    }

    @Override
    public Mono<QuestsQueryResponse> queryQuests(
            QuestsQueryRequest request, GuildPrincipal caller) {
        QuestQuery query = new QuestQuery(
                request == null ? List.of() : request.getQuestIds(),
                request == null ? null : request.getBom());
        return questQueries.query(Mono.just(query), Mono.just(caller))
                .map(result -> new QuestsQueryResponse(toData(result)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> appendQuest(
            String questId, AppendQuestRequest request, GuildPrincipal caller) {
        AppendQuestCommand command = request == null ? null : new AppendQuestCommand(
                questId,
                request.getMessage(),
                round(request.getRound()),
                toFileRefs(request.getFiles()));
        return questCommands.append(Mono.justOrEmpty(command), Mono.just(caller))
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Mono<ResumeQuestResponse> resumeQuest(
            String questId, ResumeQuestRequest request, GuildPrincipal caller) {
        return questCommands.resume(
                        Mono.just(new ResumeQuestCommand(questId)),
                        Mono.just(caller))
                .map(result -> new ResumeQuestResponse(toData(result)));
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> reportQuest(
            String questId, ReportQuestRequest request, GuildPrincipal caller) {
        ReportQuestCommand command = request == null ? null : new ReportQuestCommand(
                questId,
                round(request.getRound()),
                QuestOutcome.fromWire(request.getStatus()),
                request.getSummary(),
                toArtifactRefs(request.getArtifacts()),
                toFileRefs(request.getFiles()),
                Boolean.TRUE.equals(request.getTruncated()));
        return questCommands.report(Mono.justOrEmpty(command), Mono.just(caller))
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
            GuildPrincipal caller, String lastEventId) {
        return events.events(
                        Mono.just(new EventStreamQuery(lastEventId)),
                        Mono.just(caller))
                .map(this::frame);
    }

    @Override
    public Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
            GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
        BlobUploadCommand command = fileName == null || fileName.isBlank()
                ? null
                : new BlobUploadCommand(fileName);
        return blobs.upload(Mono.justOrEmpty(command), body, Mono.just(caller))
                .map(ref -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(new BlobUploadResponse(toData(ref))));
    }

    @Override
    public Mono<ResponseEntity<Flux<DataBuffer>>> downloadBlob(
            String questId, String digest, GuildPrincipal caller) {
        GuildIds.requireQuestId(questId);
        GuildIds.requireDigest(digest);
        return blobs.download(
                        Mono.just(new BlobDownloadQuery(questId, digest)),
                        Mono.just(caller))
                .map(this::downloadResponse);
    }

    private ServerSentEvent<GuildEvent> frame(GuildStreamEvent event) {
        GuildEvent wire = eventMapper.toWire(event);
        ServerSentEvent.Builder<GuildEvent> builder =
                ServerSentEvent.builder(wire).event(wire.eventName());
        if (event.id() != null) {
            builder.id(event.id());
        }
        return builder.build();
    }

    private ResponseEntity<Flux<DataBuffer>> downloadResponse(BlobDownload blob) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(blob.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(blob.byteSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(GuildHeaders.FILE_NAME, blob.fileName())
                .header(GuildHeaders.DIGEST, blob.digest())
                .body(blob.body());
    }

    private AvailableNodesResponse.Data toData(AvailableNodesResult result) {
        return new AvailableNodesResponse.Data(
                result.nodes().stream().map(this::toNode).toList());
    }

    private QuestsQueryResponse.Data toData(QuestQueryResult result) {
        return new QuestsQueryResponse.Data(
                result.getQuests().stream().map(this::toQuest).toList());
    }

    private AvailableNode toNode(NodeView view) {
        AvailableNode node = new AvailableNode();
        node.setId(view.id());
        node.setName(view.name());
        node.setDescription(view.description());
        node.setGroups(view.groups());
        node.setWorkspaces(view.workspaces().stream().map(this::toWorkspace).toList());
        return node;
    }

    private Workspace toWorkspace(WorkspaceView view) {
        return Workspace.of(view.key().nodeId(), view.key().remoteId(), view.title());
    }

    private Quest toQuest(QuestView view) {
        if (Boolean.TRUE.equals(view.getMissing())) {
            return Quest.missing(view.getQuestId(), view.getCode(), view.getError());
        }
        Quest quest = new Quest();
        quest.setQuestId(view.getQuestId());
        if (view.getStatus() != null) {
            quest.setStatus(view.getStatus().wireValue());
        }
        if (view.getRound() != null) {
            quest.setRound(view.getRound());
        }
        quest.setSummary(view.getSummary());
        if (view.getOutcome() != null) {
            quest.setOutcome(view.getOutcome().wireValue());
        }
        quest.setArtifacts(view.getArtifacts() == null
                ? List.of()
                : view.getArtifacts().stream().map(this::toArtifact).toList());
        quest.setFiles(view.getFiles() == null
                ? List.of()
                : view.getFiles().stream().map(this::toDescriptor).toList());
        quest.setTitle(view.getTitle());
        quest.setGroup(view.getGroupId());
        if (view.getAccess() != null
                && view.getAccess().getOwner() != null
                && view.getAccess().getGroup() != null
                && view.getAccess().getOther() != null) {
            // A partial ACL selection cannot be represented by the wire bean,
            // whose bits are all required; omit the object instead of inventing
            // the unselected bits.
            quest.setAccess(toAccess(view.getAccess()));
        }
        quest.setCheckedAt(view.getCheckedAt());
        return quest;
    }

    private Artifact toArtifact(QuestArtifactView view) {
        Artifact artifact = new Artifact();
        if (view.getPath() != null) {
            artifact.setPath(view.getPath());
        }
        artifact.setDescription(view.getDescription());
        artifact.setExists(view.getExists());
        artifact.setBytes(view.getBytes());
        artifact.setIsDirectory(view.getIsDirectory());
        return artifact;
    }

    private FileDescriptor toDescriptor(QuestFileView view) {
        FileDescriptor descriptor = new FileDescriptor();
        if (view.getDigest() != null) {
            descriptor.setDigest(view.getDigest());
        }
        if (view.getName() != null) {
            descriptor.setName(view.getName());
        }
        descriptor.setBytes(view.getBytes() == null ? 0 : view.getBytes());
        return descriptor;
    }

    private PublishQuestResponse.Data toData(PublishQuestResult result) {
        PublishQuestResponse.Data data = new PublishQuestResponse.Data();
        data.setQuestId(result.questId());
        data.setDuplicate(result.duplicate());
        data.setNotes(result.notes());
        RelayInfo relay = new RelayInfo();
        relay.setOriginNodeId(result.originNodeId());
        relay.setTargetNodeId(result.targetNodeId());
        data.setRelay(relay);
        return data;
    }

    private ResumeQuestResponse.Data toData(ResumeQuestResult result) {
        ResumeQuestResponse.Data data = new ResumeQuestResponse.Data();
        data.setRestored(result.restored());
        data.setDelivered(result.delivered());
        return data;
    }

    private WorkspaceRegistrationResponse.Data toData(WorkspaceRegistrationResult result) {
        return new WorkspaceRegistrationResponse.Data(result.count());
    }

    private BlobUploadResponse.Data toData(BlobRef ref) {
        BlobUploadResponse.Data data = new BlobUploadResponse.Data();
        data.setDigest(ref.digest());
        data.setBytes(ref.bytes());
        return data;
    }

    private RegisterWorkspacesCommand toCommand(WorkspaceRegistrationRequest request) {
        List<WorkspaceRegistration> entries = request.getWorkspaces().stream()
                .map(entry -> new WorkspaceRegistration(entry.getId(), entry.getTitle()))
                .toList();
        return new RegisterWorkspacesCommand(entries);
    }

    private PublishQuestCommand toCommand(PublishQuestRequest request, GuildPrincipal caller) {
        return new PublishQuestCommand(
                GuildIds.parseWorkspaceId(request.getWorkspace()),
                request.getTitle(),
                request.getQuest(),
                request.getQuestValue() == null ? 0 : request.getQuestValue(),
                request.getGroup(),
                toAcl(request.getAccess()),
                request.getSandboxPermission(),
                toClient(request, caller),
                toFileRefs(request.getFiles()));
    }

    private QuestClient toClient(PublishQuestRequest request, GuildPrincipal caller) {
        var client = request.getClient();
        return new QuestClient(
                caller.nodeId(),
                client == null ? caller.nodeName() : client.getNodeName(),
                client == null ? null : client.getDescription(),
                client == null ? null : client.getSessionId(),
                client == null ? null : client.getTitle());
    }

    private static QuestAcl toAcl(QuestAccess access) {
        if (access == null) {
            return QuestAcl.default750();
        }
        return new QuestAcl(access.getOwner(), access.getGroup(), access.getOther());
    }

    private static QuestAccess toAccess(QuestAclView acl) {
        QuestAccess access = new QuestAccess();
        access.setOwner(acl.getOwner());
        access.setGroup(acl.getGroup());
        access.setOther(acl.getOther());
        return access;
    }

    private static int round(Integer round) {
        return round == null ? 1 : round;
    }

    private static List<FileRef> toFileRefs(List<FileDescriptor> files) {
        if (files == null) {
            return List.of();
        }
        return files.stream()
                .map(file -> new FileRef(file.getDigest(), file.getName(), file.getBytes()))
                .toList();
    }

    private static List<io.github.hanbernate.guild.server.domain.model.ArtifactRef> toArtifactRefs(
            List<Artifact> artifacts) {
        if (artifacts == null) {
            return List.of();
        }
        return artifacts.stream()
                .map(artifact -> new io.github.hanbernate.guild.server.domain.model.ArtifactRef(
                        artifact.getPath(),
                        artifact.getDescription(),
                        artifact.getExists(),
                        artifact.getBytes(),
                        artifact.getIsDirectory()))
                .toList();
    }

    @ExceptionHandler(GuildException.class)
    public ResponseEntity<ErrorResponse> handleGuildException(GuildException failure) {
        GuildErrorCode code = failure.code();
        return ResponseEntity.status(code.httpStatus())
                .body(ErrorResponse.of(code, failure.getMessage(), null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException failure) {
        return ResponseEntity.status(GuildErrorCode.REQUEST.httpStatus())
                .body(ErrorResponse.of(GuildErrorCode.REQUEST, failure.getMessage(), null));
    }
}
