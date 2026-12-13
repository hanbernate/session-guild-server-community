package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.BatchStatusRequest;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AppendQuestResponse;
import io.github.hanbernate.guild.api.web.response.BatchStatusResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.CancelQuestResponse;
import io.github.hanbernate.guild.api.web.response.GuildEvent;
import io.github.hanbernate.guild.api.web.response.HealthResponse;
import io.github.hanbernate.guild.api.web.response.IdentityResponse;
import io.github.hanbernate.guild.api.web.response.ListWorkspacesResponse;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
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
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * HTTP contract of the guild control route.
 *
 * <p>The community and enterprise controllers implement this interface. The
 * implementation class carries {@code @RestController}; mappings, Swagger
 * metadata and the request-attribute contract live here so both editions
 * expose exactly the same surface.</p>
 */
@Tag(name = "Guild Control v1", description = "DSH Session Guild control route: workspaces, quests, events and blobs")
@SecurityScheme(
        name = GuildControlApi.SECURITY_SCHEME,
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = GuildHeaders.AUTH,
        description = "Opaque Ed25519 credential: "
                + "v1.<timestamp>.<nonce>.<key-fingerprint>.<signature>. "
                + "The only companion header is X-Guild-Node."
)
@RequestMapping(GuildProtocol.CONTROL_PATH)
public interface GuildControlApi {

    String SECURITY_SCHEME = "GuildAuth";

    @Operation(
            operationId = "getIdentity",
            summary = "Public node identity",
            description = "Returns the node id, protocol, description and Ed25519 public key. No signature required.",
            security = {}
    )
    @ApiResponse(
            responseCode = "200",
            description = "Identity",
            content = @Content(schema = @Schema(implementation = IdentityResponse.class))
    )
    @GetMapping(value = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
    Mono<IdentityResponse> getIdentity();

    @Operation(
            operationId = "getHealth",
            summary = "Basic liveness",
            description = "Signed like every control request. Only proves that the process answers and accepts "
                    + "the caller's signature; it is not used to decide node availability."
    )
    @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<HealthResponse> getHealth(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "listWorkspaces",
            summary = "List trusted nodes and operable workspaces",
            description = "Returns the nodes trusted by the authenticated caller (with their published public keys) "
                    + "and the workspaces that caller may operate on. The hub filters both lists by the caller identity."
    )
    @GetMapping(value = "/workspaces", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ListWorkspacesResponse> listWorkspaces(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller,
            @Parameter(description = "Only return workspaces of this worker node")
            @RequestParam(name = "nodeId", required = false) String nodeId
    );

    @Operation(
            operationId = "publishQuest",
            summary = "Publish a quest",
            description = "Stores an idempotent ledger row, forwards the quest to the target worker and returns its session."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Accepted and delivered",
                    content = @Content(schema = @Schema(implementation = PublishQuestResponse.class))),
            @ApiResponse(responseCode = "200", description = "Idempotent duplicate"),
            @ApiResponse(responseCode = "400", description = "Malformed request"),
            @ApiResponse(responseCode = "401", description = "Signature rejected"),
            @ApiResponse(responseCode = "403", description = "Not allowed"),
            @ApiResponse(responseCode = "409", description = "Idempotency conflict or missing blob"),
            @ApiResponse(responseCode = "413", description = "Body or files too large"),
            @ApiResponse(responseCode = "502", description = "Target worker unavailable")
    })
    @PostMapping(value = "/quests", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
            @RequestBody PublishQuestRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(
            operationId = "batchQuestStatus",
            summary = "Reconcile several quests",
            description = "Each item is answered independently; one missing quest does not fail the batch."
    )
    @PostMapping(value = "/quests/status", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<BatchStatusResponse> batchQuestStatus(
            @RequestBody BatchStatusRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(operationId = "getQuestStatus", summary = "Read one quest")
    @GetMapping(value = "/quests/{questId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<QuestStatusResponse> getQuestStatus(
            @PathVariable("questId") String questId,
            @Parameter(description = "Contractor session id, when known")
            @RequestParam(name = "sessionId", required = false) String sessionId,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(operationId = "appendQuest", summary = "Append or open the next round")
    @PostMapping(value = "/quests/{questId}/append", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<AppendQuestResponse> appendQuest(
            @PathVariable("questId") String questId,
            @RequestBody AppendQuestRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(operationId = "resumeQuest", summary = "Wake or restore the contractor session")
    @PostMapping(value = "/quests/{questId}/resume", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResumeQuestResponse> resumeQuest(
            @PathVariable("questId") String questId,
            @RequestBody ResumeQuestRequest request,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );

    @Operation(operationId = "cancelQuest", summary = "Cancel the contractor's active turn")
    @PostMapping(value = "/quests/{questId}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<CancelQuestResponse> cancelQuest(
            @PathVariable("questId") String questId,
            @RequestBody CancelQuestRequest request,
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
    Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller,
            @Parameter(description = "Replay events with a sequence greater than this value")
            @RequestHeader(name = GuildHeaders.LAST_EVENT_ID, required = false) String lastEventId
    );

    @Operation(
            operationId = "uploadBlob",
            summary = "Upload one content-addressed file",
            description = "The signature covers the empty body, matching the plugin's stream upload."
    )
    @PostMapping(value = "/blobs", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller,
            @Parameter(description = "Original file name")
            @RequestHeader(name = GuildHeaders.FILE_NAME, required = false) String fileName,
            @RequestBody Flux<DataBuffer> body
    );

    @Operation(operationId = "downloadBlob", summary = "Download one content-addressed file")
    @GetMapping(value = "/blobs/{digest}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @SecurityRequirement(name = GuildControlApi.SECURITY_SCHEME)
    Mono<ResponseEntity<Flux<DataBuffer>>> downloadBlob(
            @PathVariable("digest") String digest,
            @Parameter(hidden = true)
            @RequestAttribute(name = GuildPrincipal.ATTRIBUTE) GuildPrincipal caller
    );
}
