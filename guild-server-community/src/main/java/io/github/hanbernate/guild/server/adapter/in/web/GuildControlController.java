package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.server.application.orchestrator.AppendCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionAclView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionFileView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistration;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistrationResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.GuildControlApi;
import io.github.hanbernate.guild.api.web.CommissionAccess;
import io.github.hanbernate.guild.api.web.request.AppendCommissionRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishCommissionRequest;
import io.github.hanbernate.guild.api.web.request.CommissionsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportCommissionRequest;
import io.github.hanbernate.guild.api.web.request.ResumeCommissionRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceRegistrationRequest;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CommissionResponse;
import io.github.hanbernate.guild.api.web.response.CommissionReport;
import io.github.hanbernate.guild.api.web.response.CommissionRound;
import io.github.hanbernate.guild.api.web.response.CommissionRuntime;
import io.github.hanbernate.guild.api.web.response.ErrorResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.PublishCommissionResponse;
import io.github.hanbernate.guild.api.web.response.Commission;
import io.github.hanbernate.guild.api.web.response.CommissionsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeCommissionResponse;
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
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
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

    private static final JsonMapper BOM_MAPPER = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    private final GuildNodeOrchestrator nodes;
    private final GuildCommissionCommandOrchestrator commissionCommands;
    private final GuildCommissionQueryOrchestrator commissionQueries;
    private final GuildWorkspaceOrchestrator workspaces;
    private final GuildBlobOrchestrator blobs;
    private final GuildEventOrchestrator events;
    private final EventWireMapper eventMapper;

    public GuildControlController(
            GuildNodeOrchestrator nodes,
            GuildCommissionCommandOrchestrator commissionCommands,
            GuildCommissionQueryOrchestrator commissionQueries,
            GuildWorkspaceOrchestrator workspaces,
            GuildBlobOrchestrator blobs,
            GuildEventOrchestrator events,
            EventWireMapper eventMapper
    ) {
        this.nodes = nodes;
        this.commissionCommands = commissionCommands;
        this.commissionQueries = commissionQueries;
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
    public Mono<ResponseEntity<PublishCommissionResponse>> publishCommission(
            PublishCommissionRequest request, GuildPrincipal caller) {
        return commissionCommands.publish(
                        Mono.justOrEmpty(request).map(value -> toCommand(value, caller)),
                        Mono.just(caller))
                .map(result -> {
                    boolean replay = result.duplicate();
                    return ResponseEntity.status(replay ? HttpStatus.OK : HttpStatus.CREATED)
                            .body(new PublishCommissionResponse(toData(result)));
                });
    }

    @Override
    public Mono<CommissionsQueryResponse> queryCommissions(
            CommissionsQueryRequest request, GuildPrincipal caller) {
        CommissionQuery query = new CommissionQuery(
                request == null ? List.of() : request.getCommissionIds(),
                request == null ? null : request.getBom());
        return commissionQueries.query(Mono.just(query), Mono.just(caller))
                .map(result -> new CommissionsQueryResponse(toData(result)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<CommissionResponse> getCommission(
            String commissionId, String commissionSessionId, String bom, GuildPrincipal caller) {
        GuildIds.requireCommissionId(commissionId);
        if (commissionSessionId != null && !commissionSessionId.isBlank()) {
            GuildIds.requireNonBlank(commissionSessionId, "commissionSessionId");
        }
        CommissionQuery query = new CommissionQuery(List.of(commissionId), parseBom(bom));
        return commissionQueries.query(Mono.just(query), Mono.just(caller))
                .map(result -> {
                    List<Commission> items = result.getCommissions().stream()
                            .map(this::toCommission)
                            .toList();
                    Commission item = items.isEmpty()
                            ? Commission.missing(commissionId, GuildErrorCode.NOT_FOUND.wireCode(),
                                    "commission " + commissionId + " is not known on this Guild Server")
                            : items.get(0);
                    if (item.getStatus() == CommissionStatus.MISSING) {
                        throw new GuildException(GuildErrorCode.NOT_FOUND,
                                item.getError() == null
                                        ? "commission " + commissionId + " is not readable by this caller"
                                        : item.getError());
                    }
                    return new CommissionResponse(item);
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private static Bom parseBom(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return BOM_MAPPER.readValue(raw, Bom.class);
        } catch (Exception failure) {
            throw new GuildException(
                    GuildErrorCode.REQUEST,
                    "bom must be a valid jsonbom JSON object: " + failure.getMessage());
        }
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> appendCommission(
            String commissionId, AppendCommissionRequest request, GuildPrincipal caller) {
        AppendCommissionCommand command = request == null ? null : new AppendCommissionCommand(
                commissionId,
                request.getMessage(),
                round(request.getRound()),
                toFileRefs(request.getFiles()));
        return commissionCommands.append(Mono.justOrEmpty(command), Mono.just(caller))
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Mono<ResumeCommissionResponse> resumeCommission(
            String commissionId, ResumeCommissionRequest request, GuildPrincipal caller) {
        return commissionCommands.resume(
                        Mono.just(new ResumeCommissionCommand(commissionId)),
                        Mono.just(caller))
                .map(result -> new ResumeCommissionResponse(toData(result)));
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> reportCommission(
            String commissionId, ReportCommissionRequest request, GuildPrincipal caller) {
        CommissionReport report = request == null ? null : request.getReport();
        ReportCommissionCommand command = request == null || report == null ? null : new ReportCommissionCommand(
                commissionId,
                round(request.getRound()),
                report.getOutcome() == null
                        ? null
                        : CommissionOutcome.fromWire(report.getOutcome().wireValue()),
                report.getSummary(),
                toArtifactRefs(report.getArtifacts()),
                toFileRefs(report.getFiles()),
                Boolean.TRUE.equals(report.getTruncated()));
        return commissionCommands.report(Mono.justOrEmpty(command), Mono.just(caller))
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
            String commissionId, String digest, GuildPrincipal caller) {
        GuildIds.requireCommissionId(commissionId);
        GuildIds.requireDigest(digest);
        return blobs.download(
                        Mono.just(new BlobDownloadQuery(commissionId, digest)),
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

    private CommissionsQueryResponse.Data toData(CommissionQueryResult result) {
        return new CommissionsQueryResponse.Data(
                result.getCommissions().stream().map(this::toCommission).toList());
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
        return Workspace.of(
                view.key().nodeId(),
                view.key().remoteId(),
                view.title(),
                view.description(),
                view.descriptionUpdatedAt());
    }

    private Commission toCommission(CommissionView view) {
        if (Boolean.TRUE.equals(view.getMissing())) {
            return Commission.missing(view.getCommissionId(), view.getCode(), view.getError());
        }
        Commission commission = new Commission();
        commission.setCommissionId(view.getCommissionId());
        if (view.getStatus() != null) {
            commission.setStatus(view.getStatus());
        }
        CommissionRound currentRound = new CommissionRound();
        if (view.getRound() != null) {
            currentRound.setRound(view.getRound());
        }
        if (view.getSummary() != null
                || view.getOutcome() != null
                || (view.getArtifacts() != null && !view.getArtifacts().isEmpty())
                || (view.getFiles() != null && !view.getFiles().isEmpty())) {
            CommissionReport report = new CommissionReport();
            report.setSummary(view.getSummary());
            if (view.getOutcome() != null) {
                report.setOutcome(ReportOutcome.fromWire(view.getOutcome().wireValue()));
            }
            report.setArtifacts(view.getArtifacts() == null
                    ? List.of()
                    : view.getArtifacts().stream().map(this::toArtifact).toList());
            report.setFiles(view.getFiles() == null
                    ? List.of()
                    : view.getFiles().stream().map(this::toDescriptor).toList());
            currentRound.setLatestReport(report);
        }
        commission.setCurrentRound(currentRound);
        commission.setTitle(view.getTitle());
        commission.setGroup(view.getGroup());
        if (view.getAccess() != null
                && view.getAccess().getOwner() != null
                && view.getAccess().getGroup() != null
                && view.getAccess().getOther() != null) {
            // A partial ACL selection cannot be represented by the wire bean,
            // whose bits are all required; omit the object instead of inventing
            // the unselected bits.
            commission.setAccess(toAccess(view.getAccess()));
        }
        CommissionRuntime runtime = new CommissionRuntime();
        runtime.setCheckedAt(view.getCheckedAt());
        commission.setRuntime(runtime);
        return commission;
    }

    private Artifact toArtifact(CommissionArtifactView view) {
        Artifact artifact = new Artifact();
        artifact.setFile(view.getFile());
        artifact.setDescription(view.getDescription());
        return artifact;
    }

    private FileDescriptor toDescriptor(CommissionFileView view) {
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

    private PublishCommissionResponse.Data toData(PublishCommissionResult result) {
        PublishCommissionResponse.Data data = new PublishCommissionResponse.Data();
        data.setCommissionId(result.commissionId());
        data.setDuplicate(result.duplicate());
        data.setNotes(result.notes());
        return data;
    }

    private ResumeCommissionResponse.Data toData(ResumeCommissionResult result) {
        ResumeCommissionResponse.Data data = new ResumeCommissionResponse.Data();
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
                .map(entry -> new WorkspaceRegistration(
                        entry.getId(),
                        entry.getTitle(),
                        entry.getDescription(),
                        entry.getDescriptionUpdatedAt()))
                .toList();
        return new RegisterWorkspacesCommand(entries);
    }

    private PublishCommissionCommand toCommand(PublishCommissionRequest request, GuildPrincipal caller) {
        return new PublishCommissionCommand(
                new WorkspaceKey(
                        GuildIds.requireNodeId(request.getNode()),
                        GuildIds.requireWorkspaceRemoteId(request.getWorkspace())),
                request.getTitle(),
                request.getCommission(),
                request.getCommissionValue() == null ? 0 : request.getCommissionValue(),
                request.getGroup(),
                toAcl(request.getAccess()),
                request.getSandboxPermission(),
                toClient(request, caller),
                toFileRefs(request.getFiles()));
    }

    private CommissionClient toClient(PublishCommissionRequest request, GuildPrincipal caller) {
        var client = request.getClient();
        return new CommissionClient(
                caller.nodeId(),
                client == null ? caller.nodeName() : client.getNodeName(),
                client == null ? null : client.getDescription(),
                client == null ? null : client.getSessionId(),
                client == null ? null : client.getTitle());
    }

    private static CommissionAcl toAcl(CommissionAccess access) {
        if (access == null) {
            return CommissionAcl.default750();
        }
        return new CommissionAcl(access.getOwner(), access.getGroup(), access.getOther());
    }

    private static CommissionAccess toAccess(CommissionAclView acl) {
        CommissionAccess access = new CommissionAccess();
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

    private static List<ArtifactRef> toArtifactRefs(List<Artifact> artifacts) {
        if (artifacts == null) {
            return List.of();
        }
        return artifacts.stream()
                .map(artifact -> {
                    Integer file = artifact.getFile();
                    if (file == null) {
                        throw new IllegalArgumentException("artifact file is required");
                    }
                    return new ArtifactRef(file, artifact.getDescription());
                })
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
