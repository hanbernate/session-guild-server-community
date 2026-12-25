package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.model.Routing;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.server.application.orchestrator.AppendCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionQueryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeRegistryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionView;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.JsonBomMapper;
import io.github.hanbernate.guild.server.support.BomJson;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.github.hanbernate.guild.api.web.GuildControlApi;
import io.github.hanbernate.guild.api.web.request.AppendCommissionRequest;
import io.github.hanbernate.guild.api.web.request.ArtifactRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.CommissionReportRequest;
import io.github.hanbernate.guild.api.web.request.FileDescriptorRequest;
import io.github.hanbernate.guild.api.web.request.PublishCommissionRequest;
import io.github.hanbernate.guild.api.web.request.CommissionsQueryRequest;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.ReportCommissionRequest;
import io.github.hanbernate.guild.api.web.request.RoutingInfoRequest;
import io.github.hanbernate.guild.api.web.request.ResumeCommissionRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CommissionResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.NodeReportResponse;
import io.github.hanbernate.guild.api.web.response.PublishCommissionResponse;
import io.github.hanbernate.guild.api.web.response.CommissionsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeCommissionResponse;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Community edition HTTP adapter.
 *
 * <p>{@code guild-api} contains only the plugin-facing interface, wire DTOs and
 * the fine-grained orchestration contracts. This class depends on those narrow
 * contracts (there is no aggregate orchestrator) and owns every wire mapping:
 * request DTO → command/query, result → response DTO, SSE framing, download
 * headers and error mapping. Query orchestrator results are mapped to the wire
 * {@code data} DTOs with jsonbom and the caller's BOM; orchestrators do not
 * repeat that field selection. Each narrow orchestrator is resolved
 * independently: a lane may provide one class for several interfaces or one
 * class per interface; a missing implementation maps to a server
 * not-implemented error.</p>
 */
@RestController
public class GuildControlController extends BaseGuildController implements GuildControlApi {

    private final ObjectProvider<GuildNodeOrchestrator> nodes;
    private final ObjectProvider<GuildNodeRegistryOrchestrator> nodeRegistry;
    private final ObjectProvider<GuildCommissionCommandOrchestrator> commissionCommands;
    private final GuildCommissionQueryOrchestrator commissionQueries;
    private final ObjectProvider<GuildBlobOrchestrator> blobs;
    private final ObjectProvider<GuildEventOrchestrator> events;
    private final EventWireMapper eventMapper;
    private final JsonBomMapper jsonBomMapper;

    public GuildControlController(
            ObjectProvider<GuildNodeOrchestrator> nodes,
            ObjectProvider<GuildNodeRegistryOrchestrator> nodeRegistry,
            ObjectProvider<GuildCommissionCommandOrchestrator> commissionCommands,
            GuildCommissionQueryOrchestrator commissionQueries,
            ObjectProvider<GuildBlobOrchestrator> blobs,
            ObjectProvider<GuildEventOrchestrator> events,
            EventWireMapper eventMapper,
            JsonBomMapper jsonBomMapper
    ) {
        this.nodes = nodes;
        this.nodeRegistry = nodeRegistry;
        this.commissionCommands = commissionCommands;
        this.commissionQueries = commissionQueries;
        this.blobs = blobs;
        this.events = events;
        this.eventMapper = eventMapper;
        this.jsonBomMapper = jsonBomMapper;
    }

    @Override
    public Mono<AvailableNodesResponse> availableNodes(
            @Valid AvailableNodesRequest request, GuildPrincipal caller) {
        GuildNodeOrchestrator orchestrator = nodes.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("availableNodes");
        }
        AvailableNodesQuery query = new AvailableNodesQuery(
                request == null ? null : request.getNodeId(),
                request == null ? null : request.getGroup(),
                request == null ? null : request.getBom());
        return orchestrator.availableNodes(Mono.just(query), Mono.just(caller))
                .flatMap(result -> mapResponse(
                        query.bom(),
                        AvailableNodesResponse.Data.class,
                        "nodes",
                        Flux.fromIterable(result.getNodes())))
                .map(AvailableNodesResponse::new)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<NodeReportResponse> reportNode(
            @Valid NodeReportRequest request, GuildPrincipal caller) {
        GuildNodeRegistryOrchestrator orchestrator = nodeRegistry.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("reportNode");
        }
        ReportNodeCommand command = request == null ? null : toCommand(request);
        return orchestrator.reportNode(Mono.justOrEmpty(command), Mono.just(caller))
                .map(result -> new NodeReportResponse(toData(result)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<ResponseEntity<PublishCommissionResponse>> publishCommission(
            @Valid PublishCommissionRequest request, GuildPrincipal caller) {
        GuildCommissionCommandOrchestrator orchestrator = commissionCommands.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("publishCommission");
        }
        return orchestrator.publish(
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
            @Valid CommissionsQueryRequest request, GuildPrincipal caller) {
        CommissionQuery query = new CommissionQuery(
                request == null ? List.of() : request.getCommissionIds(),
                request == null ? null : request.getBom());
        return commissionQueries.query(Mono.just(query), Mono.just(caller))
                .flatMap(result -> mapResponse(
                        query.bom(),
                        CommissionsQueryResponse.Data.class,
                        "commissions",
                        Flux.fromIterable(result.getCommissions())))
                .map(CommissionsQueryResponse::new)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<CommissionResponse> getCommission(
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax") String commissionId,
            String commissionSessionId, String bom, GuildPrincipal caller) {
        CommissionQuery query = new CommissionQuery(List.of(commissionId), parseBom(bom));
        return commissionQueries.query(Mono.just(query), Mono.just(caller))
                .flatMap(result -> {
                    List<CommissionView> views = result.getCommissions();
                    if (views.isEmpty()) {
                        throw new GuildException(GuildErrorCode.NOT_FOUND,
                                "commission " + commissionId + " is not known on this Guild Server");
                    }
                    CommissionView first = views.get(0);
                    if (Boolean.TRUE.equals(first.getMissing())) {
                        throw new GuildException(GuildErrorCode.NOT_FOUND,
                                first.getError() == null
                                        ? "commission " + commissionId + " is not readable by this caller"
                                        : first.getError());
                    }
                    return mapResponse(
                            query.bom(),
                            CommissionsQueryResponse.Data.class,
                            "commissions",
                            Flux.fromIterable(views));
                })
                .map(data -> new CommissionResponse(data.getCommissions().get(0)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    private static Bom parseBom(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return BomJson.read(raw);
        } catch (Exception failure) {
            throw new GuildException(
                    GuildErrorCode.REQUEST,
                    "bom must be a valid jsonbom JSON object: " + failure.getMessage(),
                    failure);
        }
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> appendCommission(
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax") String commissionId,
            @Valid AppendCommissionRequest request, GuildPrincipal caller) {
        GuildCommissionCommandOrchestrator orchestrator = commissionCommands.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("appendCommission");
        }
        AppendCommissionCommand command = request == null ? null : new AppendCommissionCommand(
                commissionId,
                request.getMessage(),
                round(request.getRound()),
                toFileRefs(request.getFiles()));
        return orchestrator.append(Mono.justOrEmpty(command), Mono.just(caller))
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Mono<ResumeCommissionResponse> resumeCommission(
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax") String commissionId,
            @Valid ResumeCommissionRequest request, GuildPrincipal caller) {
        GuildCommissionCommandOrchestrator orchestrator = commissionCommands.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("resumeCommission");
        }
        return orchestrator.resume(
                        Mono.just(new ResumeCommissionCommand(commissionId)),
                        Mono.just(caller))
                .map(result -> new ResumeCommissionResponse(toData(result)));
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> reportCommission(
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax") String commissionId,
            @Valid ReportCommissionRequest request, GuildPrincipal caller) {
        GuildCommissionCommandOrchestrator orchestrator = commissionCommands.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("reportCommission");
        }
        CommissionReportRequest report = request == null ? null : request.getReport();
        ReportCommissionCommand command = request == null || report == null ? null : new ReportCommissionCommand(
                commissionId,
                round(request.getRound()),
                report.getSeq() == null ? 0 : report.getSeq(),
                report.getOutcome() == null
                        ? null
                        : CommissionOutcome.fromWire(report.getOutcome().wireValue()),
                report.getSummary(),
                report.getSuggestedNodeId(),
                report.getSuggestedWorkspaceId(),
                report.getWorkspaceDescriptionUpdatedAt() == null
                        ? null
                        : Instant.ofEpochMilli(report.getWorkspaceDescriptionUpdatedAt()),
                toArtifactRefs(report.getArtifacts()),
                toFileRefs(report.getFiles()),
                Boolean.TRUE.equals(report.getTruncated()));
        return orchestrator.report(Mono.justOrEmpty(command), Mono.just(caller))
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
            GuildPrincipal caller, String lastEventId) {
        GuildEventOrchestrator orchestrator = events.getIfAvailable();
        if (orchestrator == null) {
            return Flux.error(notImplementedError("subscribeEvents"));
        }
        return orchestrator.events(
                        Mono.just(new EventStreamQuery(lastEventId)),
                        Mono.just(caller))
                .map(this::frame);
    }

    @Override
    public Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
            GuildPrincipal caller, @Size(max = 255) String fileName, Flux<DataBuffer> body) {
        GuildBlobOrchestrator orchestrator = blobs.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("uploadBlob");
        }
        BlobUploadCommand command = fileName == null || fileName.isBlank()
                ? null
                : new BlobUploadCommand(fileName);
        return orchestrator.upload(Mono.justOrEmpty(command), body, Mono.just(caller))
                .map(ref -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(new BlobUploadResponse(toData(ref))));
    }

    @Override
    public Mono<ResponseEntity<Flux<DataBuffer>>> downloadBlob(
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax") String commissionId,
            @Pattern(regexp = ValidationUtils.DIGEST_PATTERN,
                    message = "digest has invalid syntax") String digest,
            GuildPrincipal caller) {
        GuildBlobOrchestrator orchestrator = blobs.getIfAvailable();
        if (orchestrator == null) {
            return notImplemented("downloadBlob");
        }
        return orchestrator.download(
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

    private static <T> Mono<T> notImplemented(String operation) {
        return Mono.error(notImplementedError(operation));
    }

    private static GuildException notImplementedError(String operation) {
        return new GuildException(GuildErrorCode.SERVER,
                operation + " is not implemented in the query slice");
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

    private <T> Mono<T> mapResponse(
            Bom selection,
            Class<T> targetType,
            String modelName,
            Flux<?> model
    ) {
        return Mono.from(jsonBomMapper.map(
                Mono.just(selection),
                targetType,
                Map.of(modelName, model)));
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

    private NodeReportResponse.Data toData(NodeReportResult result) {
        return new NodeReportResponse.Data(
                result.nodeId(),
                result.workspaceCount(),
                result.updatedAt() == null ? null : result.updatedAt().toString());
    }

    private BlobUploadResponse.Data toData(BlobRef ref) {
        BlobUploadResponse.Data data = new BlobUploadResponse.Data();
        data.setDigest(ref.digest());
        data.setBytes(ref.bytes());
        return data;
    }

    private ReportNodeCommand toCommand(NodeReportRequest request) {
        List<NodeWorkspace> workspaces = request.getWorkspaces() == null
                ? null
                : request.getWorkspaces().stream()
                        .map(entry -> new NodeWorkspace(
                                entry.getId(),
                                entry.getTitle(),
                                entry.getDescription(),
                                entry.getDescriptionUpdatedAt() == null
                                        ? null
                                        : Instant.ofEpochMilli(entry.getDescriptionUpdatedAt())))
                        .toList();
        return new ReportNodeCommand(
                request.getNodeId(),
                request.getName(),
                request.getDescription(),
                workspaces);
    }

    private PublishCommissionCommand toCommand(PublishCommissionRequest request, GuildPrincipal caller) {
        return new PublishCommissionCommand(
                request.getNodeId(),
                request.getWorkspaceId(),
                request.getTitle(),
                request.getCommission(),
                request.getCommissionValue() == null ? 0 : request.getCommissionValue(),
                request.getGroup(),
                toAcl(request.getAccess()),
                request.getSandboxPermission(),
                toClient(request, caller),
                toRouting(request.getRouting()),
                toFileRefs(request.getFiles()));
    }

    private static Routing toRouting(RoutingInfoRequest routing) {
        if (routing == null) {
            return null;
        }
        return new Routing(routing.getReason(), routing.getSource());
    }

    private CommissionClient toClient(PublishCommissionRequest request, GuildPrincipal caller) {
        var client = request.getClient();
        String nodeName = client == null
                || client.getNodeName() == null
                || client.getNodeName().isBlank()
                ? caller.nodeName()
                : client.getNodeName();
        return new CommissionClient(
                caller.nodeId(),
                nodeName,
                client == null ? null : client.getDescription(),
                client == null ? null : client.getSessionId(),
                client == null ? null : client.getTitle());
    }

    private static CommissionAcl toAcl(String mode) {
        if (mode == null) {
            return CommissionAcl.default750();
        }
        return CommissionAcl.fromMode(mode);
    }

    private static int round(Integer round) {
        return round == null ? 1 : round;
    }

    private static List<FileRef> toFileRefs(List<FileDescriptorRequest> files) {
        if (files == null) {
            return List.of();
        }
        return files.stream()
                .map(file -> new FileRef(file.getDigest(), file.getName(), file.getBytes()))
                .toList();
    }

    private static List<ArtifactRef> toArtifactRefs(List<ArtifactRequest> artifacts) {
        if (artifacts == null) {
            return List.of();
        }
        return artifacts.stream()
                .map(artifact -> {
                    Integer file = artifact.getFile();
                    if (file == null) {
                        throw new GuildException(GuildErrorCode.REQUEST,
                                "artifact file is required");
                    }
                    return new ArtifactRef(file, artifact.getDescription());
                })
                .toList();
    }

}
