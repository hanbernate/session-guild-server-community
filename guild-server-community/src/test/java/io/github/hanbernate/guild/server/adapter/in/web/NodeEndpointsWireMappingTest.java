package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.ErrorResponse;
import io.github.hanbernate.guild.api.web.response.NodeReportResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeRegistryOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.Instant;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Wire mapping of {@code POST /availableNodes} and {@code POST /node} at the
 * HTTP adapter boundary, exercised by calling the controller methods directly
 * (no HTTP server, no Spring context): request DTO → orchestrator
 * command/query with the signed caller, jsonbom projection of the result onto
 * the wire shape, and the shared error mapping. Field validation itself is
 * pinned by {@link NodeEndpointsRequestValidationTest}.
 */
class NodeEndpointsWireMappingTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");
    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    // ------------------------------------------------------- availableNodes

    @Test
    void availableNodesMapsFiltersAndCallerAndProjectsTheSelection() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        AvailableNodesResponse response = controller.availableNodes(
                request("""
                        {"nodeId":"winbox","group":"render-team","bom":{"nodes":{
                          "id":"","name":"","groups":"",
                          "workspaces":{"id":"","title":"",
                            "descriptionUpdatedAt":"yyyy-MM-dd'T'HH:mm:ss.SSSXXX"}}}}
                        """), CALLER).block();

        AvailableNodesQuery query = fake.availableNodesQuery;
        assertNotNull(query);
        assertEquals("winbox", query.nodeId());
        assertEquals("render-team", query.groupId());
        assertNotNull(query.bom());
        assertTrue(query.bom().get("nodes").bom().containsKey("id"));
        assertEquals("hub-dev", fake.availableNodesCaller.nodeId());

        assertNotNull(response);
        assertTrue(response.ok());
        assertEquals("", response.getCode());
        List<AvailableNode> nodes = response.getData().getNodes();
        assertEquals(1, nodes.size());
        AvailableNode node = nodes.get(0);
        assertEquals("winbox", node.getId());
        assertEquals("Render box", node.getName());
        assertEquals(List.of("render-team", "ops"), node.getGroups());
        // Fields outside the BOM are not populated.
        assertNull(node.getDescription());
        assertEquals(1, node.getWorkspaces().size());
        Workspace workspace = node.getWorkspaces().get(0);
        assertEquals("abc", workspace.getId());
        assertEquals("Render pipeline", workspace.getTitle());
        assertEquals("2026-12-20T00:00:00.000Z", workspace.getDescriptionUpdatedAt());
    }

    @Test
    void availableNodesWithoutABomFailsBeforeOrchestration() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        AvailableNodesRequest request = new AvailableNodesRequest();
        request.setNodeId("winbox");

        GuildException failure = assertThrows(GuildException.class,
                () -> controller.availableNodes(request, CALLER));
        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertNull(fake.availableNodesQuery, "no orchestration for an invalid request");
    }

    @Test
    void availableNodesWithAnEmptyBomShortCircuitsBeforeOrchestration() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        AvailableNodesRequest request = new AvailableNodesRequest();
        request.setBom(new Bom());

        GuildException failure = assertThrows(GuildException.class,
                () -> controller.availableNodes(request, CALLER));
        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertNull(fake.availableNodesQuery, "an empty selection never reaches the orchestrator");
    }

    @Test
    void availableNodesWithAMalformedBomFailsBeforeOrchestration() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        AvailableNodesRequest request = new AvailableNodesRequest();
        request.setBom(bom("{\"nodes\":\"\"}"));

        GuildException failure = assertThrows(GuildException.class,
                () -> controller.availableNodes(request, CALLER));
        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertNull(fake.availableNodesQuery);
    }

    @Test
    void availableNodesWithoutAnOrchestratorIsNotImplemented() {
        GuildControlController controller = controller(null);

        Mono<AvailableNodesResponse> pending = controller.availableNodes(
                request("""
                        {"bom":{"nodes":{"id":""}}}
                        """), CALLER);

        GuildException failure = assertThrows(GuildException.class, pending::block);
        assertEquals(GuildErrorCode.SERVER, failure.code());
        assertTrue(failure.getMessage().contains("not implemented"), failure.getMessage());
    }

    // --------------------------------------------------------------- /node

    @Test
    void reportNodeMapsTheFullSnapshotToTheCommandAndAnswersTheSummary() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        NodeReportResponse response = controller.reportNode(reportRequest("""
                {"nodeId":"hub-dev","name":"Dev box","description":"dev workstation",
                 "workspaces":[
                   {"id":"abc","title":"Render","description":"video",
                    "descriptionUpdatedAt":1798000000000},
                   {"id":"def","title":"Audio"}]}
                """), CALLER).block();

        ReportNodeCommand command = fake.reportNodeCommand;
        assertNotNull(command);
        assertEquals("hub-dev", command.nodeId());
        assertEquals("Dev box", command.name());
        assertEquals("dev workstation", command.description());
        assertEquals(2, command.workspaces().size());
        assertEquals("abc", command.workspaces().get(0).workspaceId());
        // Inbound descriptionUpdatedAt is Unix epoch milliseconds.
        assertEquals(Instant.ofEpochMilli(1798000000000L),
                command.workspaces().get(0).descriptionUpdatedAt());
        assertEquals("video", command.workspaces().get(0).description());
        assertEquals("def", command.workspaces().get(1).workspaceId());
        assertEquals("", command.workspaces().get(1).description());
        assertEquals("hub-dev", fake.reportNodeCaller.nodeId());

        assertNotNull(response);
        assertTrue(response.ok());
        assertEquals("hub-dev", response.getData().getNodeId());
        assertEquals(2, response.getData().getWorkspaceCount());
        // Outbound updatedAt is an ISO-8601 string.
        assertEquals("2026-12-24T03:58:00Z", response.getData().getUpdatedAt());
        assertEquals(Instant.parse("2026-12-24T03:58:00Z").toString(),
                response.getData().getUpdatedAt());
    }

    @Test
    void reportNodeKeepsAnEmptySnapshotAndDefaultsTheDescription() {
        FakeNodeOrchestrator fake = new FakeNodeOrchestrator();
        GuildControlController controller = controller(fake);

        NodeReportResponse response = controller.reportNode(reportRequest("""
                {"nodeId":"hub-dev","name":"Dev box","workspaces":[]}
                """), CALLER).block();

        ReportNodeCommand command = fake.reportNodeCommand;
        assertNotNull(command);
        // An empty list is a full replacement: every workspace disappears.
        assertTrue(command.workspaces().isEmpty());
        assertEquals("", command.description());

        assertNotNull(response);
        assertEquals(0, response.getData().getWorkspaceCount());
        assertEquals("hub-dev", response.getData().getNodeId());
    }

    @Test
    void reportNodeWithoutARegistryOrchestratorIsNotImplemented() {
        GuildControlController controller = controller(null);

        Mono<NodeReportResponse> pending = controller.reportNode(reportRequest("""
                {"nodeId":"hub-dev","name":"x","workspaces":[]}
                """), CALLER);

        GuildException failure = assertThrows(GuildException.class, pending::block);
        assertEquals(GuildErrorCode.SERVER, failure.code());
        assertTrue(failure.getMessage().contains("not implemented"), failure.getMessage());
    }

    // --------------------------------------------------------- error mapping

    @Test
    void guildExceptionsMapToTheirStatusAndEnvelope() {
        GuildControlController controller = controller(new FakeNodeOrchestrator());

        ResponseEntityAssertion.assertStatus(controller,
                new GuildException(GuildErrorCode.REQUEST, "bad body"),
                400, "request");
        ResponseEntityAssertion.assertStatus(controller,
                new GuildException(GuildErrorCode.CONFLICT, "already exists"),
                409, "conflict");
        ResponseEntityAssertion.assertStatus(controller,
                new GuildException(GuildErrorCode.NOT_FOUND, "gone"),
                404, "not-found");
        ResponseEntityAssertion.assertStatus(controller,
                new GuildException(GuildErrorCode.UNAUTHORIZED, "bad signature"),
                401, "unauthorized");
        ResponseEntityAssertion.assertStatus(controller,
                new GuildException(GuildErrorCode.SERVER, "boom"),
                500, "server");
    }

    @Test
    void validationFailuresMapToFourHundredRequestWithTheFieldMessage() throws Exception {
        GuildControlController controller = controller(new FakeNodeOrchestrator());

        BindingResult result = new BeanPropertyBindingResult(
                new AvailableNodesRequest(), "availableNodesRequest");
        result.addError(new FieldError("availableNodesRequest", "bom",
                "must not be null"));

        org.springframework.core.MethodParameter parameter =
                new org.springframework.core.MethodParameter(
                        io.github.hanbernate.guild.api.web.GuildControlApi.class.getMethod(
                                "availableNodes", AvailableNodesRequest.class, GuildPrincipal.class),
                        0);
        var response = controller.handleValidation(
                new WebExchangeBindException(parameter, result));
        ErrorResponse body = response.getBody();

        assertNotNull(body);
        assertEquals(400, response.getStatusCode().value());
        assertEquals("request", body.getCode());
        assertTrue(body.getError().contains("bom"), body.getError());
        assertNull(body.getData());
    }

    @Test
    void illegalArgumentsMapToFourHundredRequest() {
        GuildControlController controller = controller(new FakeNodeOrchestrator());

        var response = controller.handleIllegalArgument(
                new IllegalArgumentException("bad value"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("request", response.getBody().getCode());
        assertTrue(response.getBody().getError().contains("bad value"));
    }

    // -------------------------------------------------------------- helpers

    private static GuildControlController controller(FakeNodeOrchestrator fake) {
        return new GuildControlController(
                provider(fake),
                provider(fake),
                provider((io.github.hanbernate.guild.server.application.orchestrator
                        .GuildCommissionCommandOrchestrator) null),
                fake,
                provider((io.github.hanbernate.guild.server.application.orchestrator
                        .GuildBlobOrchestrator) null),
                provider((io.github.hanbernate.guild.server.application.orchestrator
                        .GuildEventOrchestrator) null),
                new EventWireMapper(),
                new ReactorJsonBomMapper());
    }

    private static AvailableNodesRequest request(String json) {
        try {
            return JSON.readValue(json, AvailableNodesRequest.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static NodeReportRequest reportRequest(String json) {
        try {
            return JSON.readValue(json, NodeReportRequest.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static Bom bom(String json) {
        try {
            return JSON.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static <T> ObjectProvider<T> provider(T instance) {
        return new ObjectProvider<>() {
            @Override
            public T getObject() {
                return instance;
            }

            @Override
            public T getIfAvailable() {
                return instance;
            }

            @Override
            public T getIfUnique() {
                return instance;
            }

            @Override
            public Iterator<T> iterator() {
                return instance == null
                        ? java.util.Collections.emptyIterator()
                        : List.of(instance).iterator();
            }
        };
    }

    private static final class FakeNodeOrchestrator implements
            GuildNodeOrchestrator,
            GuildNodeRegistryOrchestrator,
            io.github.hanbernate.guild.server.application.orchestrator
                    .GuildCommissionQueryOrchestrator {

        AvailableNodesQuery availableNodesQuery;
        GuildPrincipal availableNodesCaller;
        ReportNodeCommand reportNodeCommand;
        GuildPrincipal reportNodeCaller;

        @Override
        public Mono<AvailableNodesResult> availableNodes(
                Mono<AvailableNodesQuery> query, Mono<GuildPrincipal> caller) {
            return Mono.zip(query, caller, (value, principal) -> {
                availableNodesQuery = value;
                availableNodesCaller = principal;
                return new AvailableNodesResult(List.of(new NodeView(
                        "winbox",
                        "Render box",
                        null,
                        List.of("render-team", "ops"),
                        List.of(new WorkspaceView(
                                "abc", "Render pipeline", null, "2026-12-20T00:00:00Z")))));
            });
        }

        @Override
        public Mono<io.github.hanbernate.guild.server.application.orchestrator
                .CommissionQueryResult> query(
                Mono<io.github.hanbernate.guild.server.application.orchestrator
                        .CommissionQuery> request,
                Mono<GuildPrincipal> caller) {
            return Mono.empty();
        }

        @Override
        public Mono<NodeReportResult> reportNode(
                Mono<ReportNodeCommand> command, Mono<GuildPrincipal> caller) {
            return Mono.zip(command, caller, (value, principal) -> {
                reportNodeCommand = value;
                reportNodeCaller = principal;
                return new NodeReportResult(
                        value.nodeId(),
                        value.workspaces().size(),
                        Instant.parse("2026-12-24T03:58:00Z"));
            });
        }
    }

    /** Small helper so the envelope assertions stay readable. */
    private static final class ResponseEntityAssertion {
        static void assertStatus(
                GuildControlController controller,
                GuildException failure,
                int status,
                String code) {
            var response = controller.handleGuildException(failure);
            ErrorResponse body = response.getBody();
            assertNotNull(body);
            assertEquals(status, response.getStatusCode().value());
            assertEquals(code, body.getCode());
            assertEquals(failure.getMessage(), body.getError());
            assertFalse(body.ok());
        }
    }
}
