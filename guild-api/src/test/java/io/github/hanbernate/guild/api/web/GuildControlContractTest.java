package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.Acceptance;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishCommissionRequest;
import io.github.hanbernate.guild.api.web.request.CommissionsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportCommissionRequest;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.github.hanbernate.guild.api.web.response.NodeReportResponse;
import io.github.hanbernate.guild.api.web.response.Commission;
import io.github.hanbernate.guild.api.web.response.CommissionReport;
import io.github.hanbernate.guild.api.web.response.CommissionRound;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.guild.api.web.response.event.BlobUploadedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAppendedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionAssignedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionReportedEvent;
import io.github.hanbernate.guild.api.web.response.event.CommissionResumedEvent;
import io.github.hanbernate.guild.api.web.response.event.ReadyEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import java.util.regex.PatternSyntaxException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Frozen-contract assertions for the plugin-facing surface: endpoint
 * annotations, DTO defaults and JSR303 constraint metadata, error codes,
 * envelope, events and the shared principal. Behavioural Bean Validation is
 * exercised in the community module where a validator implementation exists.
 */
class GuildControlContractTest {

    // ---------------------------------------------------------------- endpoints

    @Test
    void controlRouteExposesElevenEndpointsUnderTheVersionedPrefix() throws Exception {
        RequestMapping root = GuildControlApi.class.getAnnotation(RequestMapping.class);
        assertNotNull(root);
        assertEquals(GuildProtocol.CONTROL_PATH, root.value()[0]);
        assertEquals("/guild-remote/v1", GuildProtocol.CONTROL_PATH);

        Method[] methods = GuildControlApi.class.getMethods();
        long mapped = Arrays.stream(methods)
                .filter(method -> method.isAnnotationPresent(GetMapping.class)
                        || method.isAnnotationPresent(PostMapping.class))
                .count();
        assertEquals(11, mapped);
    }

    @Test
    void availableNodesIsAPostUnderTheControlPathWithSignedCaller() throws Exception {
        Method method = GuildControlApi.class.getMethod(
                "availableNodes", AvailableNodesRequest.class, GuildPrincipal.class);

        PostMapping mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping);
        assertEquals("/availableNodes", mapping.value()[0]);
        assertTrue(List.of(mapping.consumes()).contains("application/json"));
        assertTrue(List.of(mapping.produces()).contains("application/json"));

        Operation operation = method.getAnnotation(Operation.class);
        assertNotNull(operation);
        assertEquals("availableNodes", operation.operationId());
        assertFalse(operation.summary().isBlank());

        assertNotNull(method.getAnnotation(SecurityRequirement.class));

        Parameter[] parameters = method.getParameters();
        assertTrue(parameters[0].isAnnotationPresent(RequestBody.class));
        assertTrue(parameters[0].isAnnotationPresent(jakarta.validation.Valid.class));
        assertTrue(parameters[1].isAnnotationPresent(RequestAttribute.class));
        assertEquals(GuildPrincipal.ATTRIBUTE,
                parameters[1].getAnnotation(RequestAttribute.class).name());
    }

    @Test
    void reportNodeIsAPostThatCarriesTheSignedCaller() throws Exception {
        Method method = GuildControlApi.class.getMethod(
                "reportNode", NodeReportRequest.class, GuildPrincipal.class);

        PostMapping mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping);
        assertEquals("/node", mapping.value()[0]);
        assertTrue(List.of(mapping.consumes()).contains("application/json"));
        assertTrue(List.of(mapping.produces()).contains("application/json"));

        Operation operation = method.getAnnotation(Operation.class);
        assertNotNull(operation);
        assertEquals("reportNode", operation.operationId());

        assertNotNull(method.getAnnotation(SecurityRequirement.class));

        Parameter[] parameters = method.getParameters();
        assertTrue(parameters[0].isAnnotationPresent(RequestBody.class));
        assertTrue(parameters[0].isAnnotationPresent(jakarta.validation.Valid.class));
        assertTrue(parameters[1].isAnnotationPresent(RequestAttribute.class));
        assertEquals(GuildPrincipal.ATTRIBUTE,
                parameters[1].getAnnotation(RequestAttribute.class).name());
    }

    @Test
    void httpContractCarriesSwaggerMetadata() throws Exception {
        assertTrue(GuildControlApi.class.isAnnotationPresent(Tag.class));
        assertTrue(GuildControlApi.class.isAnnotationPresent(SecurityScheme.class));
        assertTrue(AvailableNodesRequest.class.isAnnotationPresent(Schema.class));
        assertTrue(NodeReportRequest.class.isAnnotationPresent(Schema.class));
        assertTrue(GuildControlApi.class
                .getMethod("publishCommission", PublishCommissionRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("queryCommissions", CommissionsQueryRequest.class, GuildPrincipal.class)
                .isAnnotationPresent(PostMapping.class));
        assertTrue(GuildControlApi.class
                .getMethod("downloadBlob", String.class, String.class, GuildPrincipal.class)
                .isAnnotationPresent(GetMapping.class));
    }

    // ------------------------------------------------------ availableNodes DTO

    @Test
    void availableNodesRequestHasNoDefaultsAndRequiresTheBom() {
        AvailableNodesRequest request = new AvailableNodesRequest();
        assertNull(request.getNodeId());
        assertNull(request.getGroup());
        assertNull(request.getBom());

        assertNotNull(constraint(AvailableNodesRequest.class, "bom", NotNull.class));
        assertNotNull(constraint(AvailableNodesRequest.class, "bom",
                io.github.hanbernate.guild.api.validation.ValidAvailableNodesBom.class));

        Pattern nodeId = constraint(AvailableNodesRequest.class, "nodeId", Pattern.class);
        assertMatches(nodeId.regexp(), "");
        assertMatches(nodeId.regexp(), "   ");
        assertMatches(nodeId.regexp(), "winbox");
        assertMatches(nodeId.regexp(), "win-box_1.a");
        assertRejects(nodeId.regexp(), "bad node");
        assertRejects(nodeId.regexp(), "winbox/extra");

        Pattern group = constraint(AvailableNodesRequest.class, "group", Pattern.class);
        assertMatches(group.regexp(), "");
        assertMatches(group.regexp(), "render-team");
        assertRejects(group.regexp(), "bad group!");
    }

    @Test
    void availableNodesResponseKeepsTheUnifiedEnvelopeAndNestedWorkspaces() {
        AvailableNodesResponse response = new AvailableNodesResponse();
        assertEquals("", response.getCode());
        assertNull(response.getError());
        assertNull(response.getTraceId());
        assertTrue(response.ok());

        AvailableNodesResponse.Data data = response.getData() == null
                ? new AvailableNodesResponse.Data()
                : response.getData();
        assertTrue(data.getNodes().isEmpty());

        AvailableNode node = new AvailableNode();
        node.setId("winbox");
        node.setGroups(List.of("render-team", "ops"));
        node.setWorkspaces(List.of(Workspace.of("abc", "Render pipeline")));
        response.setData(new AvailableNodesResponse.Data(List.of(node)));

        assertTrue(response.ok());
        AvailableNode first = response.getData().getNodes().get(0);
        assertEquals("winbox", first.getId());
        assertEquals(List.of("render-team", "ops"), first.getGroups());
        // Workspaces belong to the parent node: only the workspace id travels.
        Workspace workspace = first.getWorkspaces().get(0);
        assertEquals("abc", workspace.getId());
        assertNotNull(workspace.getTitle());
        assertThrows(GuildException.class, () -> Workspace.of("../escape", "title"));
    }

    // --------------------------------------------------------- node report DTO

    @Test
    void nodeReportRequestCarriesTheSnapshotLimits() {
        assertEquals(500, NodeReportRequest.MAX_WORKSPACES);
        assertEquals(200, NodeReportRequest.MAX_NAME_LENGTH);
        assertEquals(2048, NodeReportRequest.MAX_DESCRIPTION_LENGTH);

        assertNotNull(constraint(NodeReportRequest.class, "nodeId", NotBlank.class));
        Pattern nodeId = constraint(NodeReportRequest.class, "nodeId", Pattern.class);
        assertEquals(io.github.hanbernate.guild.api.ValidationUtils.NODE_ID_PATTERN, nodeId.regexp());
        assertMatches(nodeId.regexp(), "winbox");
        assertRejects(nodeId.regexp(), "bad node");

        assertNotNull(constraint(NodeReportRequest.class, "name", NotBlank.class));
        Size name = constraint(NodeReportRequest.class, "name", Size.class);
        assertEquals(200, name.max());

        Size description = constraint(NodeReportRequest.class, "description", Size.class);
        assertEquals(2048, description.max());

        assertNotNull(constraint(NodeReportRequest.class, "workspaces", NotNull.class));
        Size workspaces = constraint(NodeReportRequest.class, "workspaces", Size.class);
        assertEquals(500, workspaces.max());
        // @NotNull/@Valid live on the element type of the list.
        assertNotNull(typeArgumentConstraint(NodeReportRequest.class, "workspaces",
                jakarta.validation.Valid.class));
        assertNotNull(typeArgumentConstraint(NodeReportRequest.class, "workspaces", NotNull.class));

        assertNotNull(NodeReportRequest.class
                .getAnnotation(io.github.hanbernate.guild.api.validation.UniqueWorkspaceIds.class));
    }

    @Test
    void workspaceDescriptorTakesUnixEpochMillisAndNeverPaths() {
        WorkspaceDescriptor descriptor = new WorkspaceDescriptor();
        assertNull(descriptor.getId());
        assertNull(descriptor.getDescriptionUpdatedAt());

        Pattern id = constraint(WorkspaceDescriptor.class, "id", Pattern.class);
        assertEquals(io.github.hanbernate.guild.api.ValidationUtils.WORKSPACE_ID_PATTERN, id.regexp());
        assertNotNull(constraint(WorkspaceDescriptor.class, "id", NotBlank.class));
        assertMatches(id.regexp(), "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11");
        assertRejects(id.regexp(), "winbox/6b0e6f0e");

        PositiveOrZero epoch = constraint(WorkspaceDescriptor.class, "descriptionUpdatedAt",
                PositiveOrZero.class);
        assertNotNull(epoch);
        Size title = constraint(WorkspaceDescriptor.class, "title", Size.class);
        assertEquals(200, title.max());
        Size description = constraint(WorkspaceDescriptor.class, "description", Size.class);
        assertEquals(2048, description.max());

        descriptor.setId("abc");
        descriptor.setTitle("Render pipeline");
        descriptor.setDescription("视频渲染工作区");
        descriptor.setDescriptionUpdatedAt(1798000000000L);
        assertEquals(1798000000000L, descriptor.getDescriptionUpdatedAt());
    }

    @Test
    void nodeReportResponseWrapsTheSnapshotInTheEnvelope() {
        NodeReportResponse response = new NodeReportResponse(
                new NodeReportResponse.Data("winbox", 2, "2026-12-24T03:58:00Z"));

        assertTrue(response.ok());
        assertEquals("", response.getCode());
        assertEquals("winbox", response.getData().getNodeId());
        assertEquals(2, response.getData().getWorkspaceCount());
        assertEquals("2026-12-24T03:58:00Z", response.getData().getUpdatedAt());
    }

    // ----------------------------------------------------------- shared pieces

    @Test
    void publishRequestKeepsWireDefaults() {
        PublishCommissionRequest request = new PublishCommissionRequest();
        assertEquals(0L, request.getCommissionValue());
        assertEquals("750", request.getAccess());
        assertNotNull(request.getFiles());
        assertTrue(request.getFiles().isEmpty());
        assertNull(request.getRouting());

        // An omitted value keeps the wire default of 0; an explicit null is
        // allowed by @PositiveOrZero and is defaulted by the command mapping.
        request.setCommissionValue(null);
        assertNull(request.getCommissionValue());
        request.setCommissionValue(1000L);
        assertEquals(1000L, request.getCommissionValue());
    }

    @Test
    void publishRequestCarriesJsR303ConstraintsInsteadOfSetterChecks() {
        assertNotNull(constraint(PublishCommissionRequest.class, "nodeId", NotBlank.class));
        assertNotNull(constraint(PublishCommissionRequest.class, "workspaceId", NotBlank.class));
        assertNotNull(constraint(PublishCommissionRequest.class, "commission", NotBlank.class));
        assertNotNull(constraint(PublishCommissionRequest.class, "commissionValue",
                PositiveOrZero.class));
        assertNotNull(constraint(PublishCommissionRequest.class, "routing", NotNull.class));

        Pattern access = constraint(PublishCommissionRequest.class, "access", Pattern.class);
        assertMatches(access.regexp(), "750");
        assertRejects(access.regexp(), "888");
        assertRejects(access.regexp(), "rwxr-x---");
    }

    @Test
    void commissionQueryIsBoundedByIdListByConstraint() {
        CommissionsQueryRequest request = new CommissionsQueryRequest();
        assertTrue(request.getCommissionIds().isEmpty());

        Size bound = constraint(CommissionsQueryRequest.class, "commissionIds", Size.class);
        assertEquals(GuildProtocol.MAX_BATCH_STATUS, bound.max());

        request.setCommissionIds(List.of("q-1", "q-2"));
        assertEquals(List.of("q-1", "q-2"), request.getCommissionIds());
    }

    @Test
    void errorCodesKeepTheirWireAndHttpMapping() {
        assertEquals("conflict", GuildErrorCode.CONFLICT.wireCode());
        assertEquals(409, GuildErrorCode.CONFLICT.httpStatus());
        assertTrue(GuildErrorCode.CONFLICT.terminal());
        assertEquals("unauthorized", GuildErrorCode.UNAUTHORIZED.wireCode());
        assertEquals(401, GuildErrorCode.UNAUTHORIZED.httpStatus());
        assertEquals("request", GuildErrorCode.REQUEST.wireCode());
        assertEquals(400, GuildErrorCode.REQUEST.httpStatus());
        assertEquals("server", GuildErrorCode.SERVER.wireCode());
        assertEquals(500, GuildErrorCode.SERVER.httpStatus());
        assertEquals("forbidden", GuildErrorCode.FORBIDDEN.wireCode());
        assertEquals(403, GuildErrorCode.FORBIDDEN.httpStatus());
        assertFalse(GuildErrorCode.TIMEOUT.terminal());
        assertEquals(GuildErrorCode.NOT_FOUND, GuildErrorCode.fromWire("not-found").orElseThrow());
        assertTrue(GuildErrorCode.fromWire("unknown").isEmpty());

        GuildException failure = new GuildException(GuildErrorCode.REQUEST, "bad body");
        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertEquals("bad body", failure.getMessage());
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
        completed.setRound(2);
        completed.setOutcome(ReportOutcome.COMPLETED);
        completed.setSummary("done");
        completed.setTitle("title");
        Artifact artifact = new Artifact();
        artifact.setFile(0);
        artifact.setDescription("out");
        completed.setArtifacts(List.of(artifact));

        assertEquals(CommissionStatus.COMPLETED, completed.statusValue());
        assertEquals("done", completed.getSummary());
        assertEquals(2, completed.getRound());
        assertEquals(ReportOutcome.COMPLETED, completed.getOutcome());
        assertEquals("out", completed.getArtifacts().get(0).getDescription());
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
        assigned.setNodeId("winbox");
        assigned.setWorkspaceId("abc");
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
        assertEquals("winbox", assigned.getNodeId());
        assertEquals("abc", assigned.getWorkspaceId());
    }

    @Test
    void artifactIsANonNegativeIndexIntoTheSameReportFiles() {
        Artifact artifact = new Artifact();
        artifact.setFile(0);
        artifact.setDescription("main output");

        assertEquals(0, artifact.getFile());
        assertEquals("main output", artifact.getDescription());
        assertNotNull(constraint(io.github.hanbernate.guild.api.web.request.ArtifactRequest.class,
                "file", NotNull.class));
        assertNotNull(constraint(io.github.hanbernate.guild.api.web.request.ArtifactRequest.class,
                "file", jakarta.validation.constraints.Min.class));
    }

    @Test
    void reportRequestValidatesRoundAndOutcomeOnTheWire() {
        ReportCommissionRequest request = new ReportCommissionRequest();
        assertNull(request.getRound());
        assertNotNull(constraint(ReportCommissionRequest.class, "round", NotNull.class));
        assertNotNull(constraint(ReportCommissionRequest.class, "round",
                jakarta.validation.constraints.Min.class));
        assertNotNull(constraint(ReportCommissionRequest.class, "report", NotNull.class));

        assertThrows(GuildException.class, () -> ReportOutcome.fromWire("cancelled"));
        assertEquals(ReportOutcome.DECLINED, ReportOutcome.fromWireOrNull("declined"));
    }

    @Test
    void principalCarriesTheAuthNonceWithoutChangingTheWire() {
        GuildPrincipal legacy = new GuildPrincipal("hub", "Hub");
        assertNull(legacy.authNonce());
        assertEquals(GuildProtocol.AUTH_ED25519, legacy.authSource());

        GuildPrincipal replayKey = new GuildPrincipal("hub", "Hub", "ed25519", "nonce-1");
        assertEquals("nonce-1", replayKey.authNonce());
        assertEquals("ed25519", replayKey.authSource());

        GuildPrincipal blankName = new GuildPrincipal("hub", "  ");
        assertEquals("hub", blankName.nodeName());
    }

    @Test
    void envelopeFailureCarriesCodeErrorAndNoData() {
        HttpResponse<String> failure = HttpResponse.failure("conflict", "already exists", "trace-1");

        assertEquals("conflict", failure.getCode());
        assertEquals("already exists", failure.getError());
        assertEquals("trace-1", failure.getTraceId());
        assertNull(failure.getData());
        assertFalse(failure.ok());
    }

    // --------------------------------------------------------------- utilities

    private static <A extends Annotation> A constraint(
            Class<?> type, String fieldName, Class<A> annotation) {
        Field field;
        try {
            field = type.getDeclaredField(fieldName);
        } catch (NoSuchFieldException failure) {
            throw new AssertionError(type.getSimpleName() + " has no field " + fieldName, failure);
        }
        A present = field.getAnnotation(annotation);
        assertNotNull(present, type.getSimpleName() + "." + fieldName + " needs @" +
                annotation.getSimpleName());
        return present;
    }

    private static <A extends Annotation> A typeArgumentConstraint(
            Class<?> type, String fieldName, Class<A> annotation) {
        try {
            java.lang.reflect.AnnotatedType annotated =
                    type.getDeclaredField(fieldName).getAnnotatedType();
            if (annotated instanceof java.lang.reflect.AnnotatedParameterizedType parameterized) {
                for (java.lang.reflect.AnnotatedType argument
                        : parameterized.getAnnotatedActualTypeArguments()) {
                    A present = argument.getAnnotation(annotation);
                    if (present != null) {
                        return present;
                    }
                }
            }
        } catch (NoSuchFieldException failure) {
            throw new AssertionError(type.getSimpleName() + " has no field " + fieldName, failure);
        }
        throw new AssertionError(type.getSimpleName() + "." + fieldName + " element type needs @" +
                annotation.getSimpleName());
    }

    private static void assertMatches(String regexp, String value) {
        assertTrue(java.util.regex.Pattern.compile(regexp).matcher(value).matches(),
                "'" + value + "' should match " + regexp);
    }

    private static void assertRejects(String regexp, String value) {
        assertFalse(java.util.regex.Pattern.compile(regexp).matcher(value).matches(),
                "'" + value + "' should not match " + regexp);
    }
}
