package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.web.request.AppendCommissionRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishCommissionRequest;
import io.github.hanbernate.guild.api.web.request.CommissionsQueryRequest;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.ReportCommissionRequest;
import io.github.hanbernate.guild.api.web.request.ResumeCommissionRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.CommissionResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.NodeReportResponse;
import io.github.hanbernate.guild.api.web.response.PublishCommissionResponse;
import io.github.hanbernate.guild.api.web.response.CommissionsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeCommissionResponse;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * HTTP contract of the guild control route.
 *
 * <p>The community and enterprise controllers implement this interface. The
 * implementation class carries {@code @RestController}; mappings, Swagger
 * metadata and the request-attribute contract live here so both editions
 * expose exactly the same surface.</p>
 */
@Tag(name = "Guild Control v1", description = "DSH Session Guild control route: workspaces, commissions, events and blobs")
@SecurityScheme(
        name = GuildControlApi.SECURITY_SCHEME,
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = GuildHeaders.AUTH,
        description = "Opaque signed credential (Ed25519 or RSA): "
                + "v1.<timestamp>.<nonce>.<key-fingerprint>.<signature>. "
                + "The signature algorithm follows the registered node key; "
                + "the only companion header is X-Guild-Node."
)
@RequestMapping(GuildProtocol.CONTROL_PATH)
public interface GuildControlApi {

    String SECURITY_SCHEME = "GuildAuth";

    @Operation(
            operationId = "availableNodes",
            summary = "Query available nodes and their workspaces",
            description = "Returns nodes trusted by the authenticated caller, with workspaces nested. "
                    + "The request body carries filters and a jsonbom field-selection tree."
    )
    @PostMapping(value = "/availableNodes", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<AvailableNodesResponse> availableNodes(
            @Valid @RequestBody AvailableNodesRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "reportNode",
            summary = "Report the caller's complete node profile",
            description = "The caller reports its display profile and full workspace snapshot. "
                    + "The signed node identity is authoritative; the body nodeId must equal it."
    )
    @PostMapping(value = "/node", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<NodeReportResponse> reportNode(
            @Valid @RequestBody NodeReportRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "publishCommission",
            summary = "Publish a commission",
            description = "Stores an idempotent ledger row and queues the commission for the target node. "
                    + "A 201 means the commission reached the Guild Server, not that the target created a session yet."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Accepted by the Guild Server and queued",
                    content = @Content(schema = @Schema(implementation = PublishCommissionResponse.class))),
            @ApiResponse(responseCode = "200", description = "Idempotent duplicate"),
            @ApiResponse(responseCode = "400", description = "Malformed request"),
            @ApiResponse(responseCode = "401", description = "Signature rejected"),
            @ApiResponse(responseCode = "403", description = "Not allowed"),
            @ApiResponse(responseCode = "409", description = "Idempotency conflict or missing blob"),
            @ApiResponse(responseCode = "413", description = "Body or files too large")
    })
    @PostMapping(value = "/commissions/publish", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<PublishCommissionResponse>> publishCommission(
            @Valid @RequestBody PublishCommissionRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "queryCommissions",
            summary = "Query commissions on demand",
            description = "Reads commissions by id. The request is the id list plus a jsonbom tree that selects "
                    + "which response fields are populated."
    )
    @PostMapping(value = "/commissions", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<CommissionsQueryResponse> queryCommissions(
            @Valid @RequestBody CommissionsQueryRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "getCommission",
            summary = "Read one commission",
            description = "Single-id read returning the shared Commission shape. An unknown or not-readable id "
                    + "answers 404 not-found; the batch query reports the same id as an item-level "
                    + "status=\"missing\" row instead. The optional commissionSessionId query parameter exists "
                    + "for wire parity with the direct peer dialect; the Guild Server does not track agent commission "
                    + "sessions and ignores it."
    )
    @GetMapping(value = "/commissions/{commissionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<CommissionResponse> getCommission(
            @PathVariable("commissionId")
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax")
            String commissionId,
            @Parameter(description = "Optional agent commissionSession id; accepted for wire parity, ignored by the Guild Server")
            @RequestParam(name = "commissionSessionId", required = false) String commissionSessionId,
            @Parameter(description = "Optional URL-encoded jsonbom tree (JSON object) selecting response fields; "
                    + "same root shape as POST /commissions.bom",
                    example = "{\"commissions\":{\"commissionId\":\"\",\"status\":\"\"}}")
            @RequestParam(name = "bom", required = false) String bom,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "appendCommission",
            summary = "Append or open the next round",
            description = "Returns the shared envelope with an empty data object: the request already carries "
                    + "what the caller knows, and the receiver resolves session and round itself."
    )
    @PostMapping(value = "/commissions/{commissionId}/append", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<HttpResponse<Map<String, Object>>> appendCommission(
            @PathVariable("commissionId")
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax")
            String commissionId,
            @Valid @RequestBody AppendCommissionRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(operationId = "resumeCommission", summary = "Wake or restore the agent session")
    @PostMapping(value = "/commissions/{commissionId}/resume", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResumeCommissionResponse> resumeCommission(
            @PathVariable("commissionId")
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax")
            String commissionId,
            @Valid @RequestBody ResumeCommissionRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "reportCommission",
            summary = "Report one round from the receiving node",
            description = "The uplink half of the receiver side. The Guild Server records the round, settles the "
                    + "commission and emits commission.reported to the initiating node. Returns the shared envelope "
                    + "with an empty data object."
    )
    @PostMapping(value = "/commissions/{commissionId}/report", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<HttpResponse<Map<String, Object>>> reportCommission(
            @PathVariable("commissionId")
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax")
            String commissionId,
            @Valid @RequestBody ReportCommissionRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "subscribeEvents",
            summary = "Subscribe to relayed reports",
            description = "SSE; the first frame is ready. Last-Event-ID replays durable events for this origin."
    )
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    @ApiResponse(responseCode = "200", description = "SSE stream; data payload is one of the GuildEvent variants",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = GuildEvent.class)))
    Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller,
            @Parameter(description = "Replay events with a sequence greater than this value")
            @RequestHeader(name = GuildHeaders.LAST_EVENT_ID, required = false) String lastEventId
    );

    @Operation(
            operationId = "uploadBlob",
            summary = "Upload one content-addressed file",
            description = "The signature covers the empty body, matching the plugin's stream upload. "
                    + "Uploaded bytes are staged only until the receiving node pulls them or the retention expires."
    )
    @PostMapping(value = "/blobs", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller,
            @Parameter(description = "Original file name")
            @RequestHeader(name = GuildHeaders.FILE_NAME, required = false)
            @Size(max = 255)
            String fileName,
            @RequestBody Flux<DataBuffer> body
    );

    @Operation(
            operationId = "downloadBlob",
            summary = "Download one attachment a commission references",
            description = "The caller must be able to read the commission (owner, target, or an ACL reader). "
                    + "Signature covers the empty body. The response is streamed octet-stream with "
                    + "X-Guild-Digest and X-Guild-File-Name headers."
    )
    @GetMapping(value = "/commissions/{commissionId}/blobs/{digest}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<Flux<DataBuffer>>> downloadBlob(
            @PathVariable("commissionId")
            @Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
                    message = "commissionId has invalid syntax")
            String commissionId,
            @PathVariable("digest")
            @Pattern(regexp = ValidationUtils.DIGEST_PATTERN, message = "digest has invalid syntax")
            String digest,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );
}
