package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.validation.UniqueWorkspaceIds;
import io.github.hanbernate.guild.api.validation.UniqueWorkspaceIdsValidator;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@code POST /node} snapshot contract: the body carries the complete
 * profile plus the full workspace replacement set, workspace ids are unique
 * within one snapshot, and the OpenAPI document agrees.
 */
class NodeReportContractTest {

    private final UniqueWorkspaceIdsValidator validator = new UniqueWorkspaceIdsValidator();

    // ------------------------------------------------------- snapshot rules

    @Test
    void workspaceIdsMustBeUniqueWithinOneSnapshot() {
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid(request((WorkspaceDescriptor[]) null), null));
        assertTrue(validator.isValid(request(
                descriptor("abc"), descriptor("def")), null));
        assertTrue(validator.isValid(request(descriptor(null)), null));

        assertFalse(validator.isValid(request(
                descriptor("abc"), descriptor("abc")), null),
                "a duplicated workspace id would double-report one row");
    }

    @Test
    void snapshotRequestCarriesACompleteReplacementList() {
        NodeReportRequest request = request(descriptor("abc"));
        request.setName("渲染机");
        request.setDescription("视频渲染专用节点");

        assertEquals("渲染机", request.getName());
        assertEquals("视频渲染专用节点", request.getDescription());
        assertNotNull(request.getWorkspaces());
        assertEquals(1, request.getWorkspaces().size());

        // An empty list is a legal full snapshot: the node exposes nothing.
        NodeReportRequest cleared = request();
        cleared.setWorkspaces(List.of());
        assertTrue(cleared.getWorkspaces().isEmpty());
    }

    @Test
    void uniqueConstraintDeclaresItsDefaultMessage() throws Exception {
        UniqueWorkspaceIds annotation = NodeReportRequest.class.getAnnotation(UniqueWorkspaceIds.class);
        assertNotNull(annotation);
        assertTrue(annotation.message().contains("unique"), annotation.message());
    }

    // --------------------------------------------------------------- OpenAPI

    @Test
    void openapiDeclaresTheNodeReportEndpoint() {
        String section = AvailableNodesContractTest.pathSection("/node");

        assertTrue(section.contains("operationId: reportNode"), section);
        assertTrue(section.contains("$ref: \"#/components/schemas/NodeReportRequest\""), section);
        assertTrue(section.contains("$ref: \"#/components/schemas/NodeReportResponse\""), section);
        assertTrue(section.contains("\"400\":"), section);
        assertTrue(section.contains("\"401\":"), section);
        assertTrue(section.contains("\"404\":"), section);
        assertTrue(section.contains("The signed node identity is authoritative"), section);
        assertTrue(section.contains("an empty list exposes nothing"), section);
    }

    @Test
    void openapiNodeReportRequestRequiresProfileAndWorkspaceSnapshot() {
        String request = AvailableNodesContractTest.schemaSection("NodeReportRequest");

        assertTrue(request.contains("required: [nodeId, name, workspaces]"), request);
        assertTrue(request.contains("maxItems: 500"), request);
        assertTrue(request.contains("maxLength: 200"), request);
        assertTrue(request.contains("maxLength: 2048"), request);
        assertTrue(request.contains("Must equal the signed X-Guild-Node identity"), request);
        assertTrue(request.contains("$ref: \"#/components/schemas/WorkspaceDescriptor\""), request);

        String descriptor = AvailableNodesContractTest.schemaSection("WorkspaceDescriptor");
        assertTrue(descriptor.contains("required: [id]"), descriptor);
        assertTrue(descriptor.contains("format: int64"), descriptor);
        assertTrue(descriptor.contains("Unix epoch milliseconds"), descriptor);
        assertTrue(descriptor.contains("pattern: \"^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$\""), descriptor);
    }

    @Test
    void openapiNodeReportResponseCarriesTheSnapshotSummary() {
        String response = AvailableNodesContractTest.schemaSection("NodeReportResponse");
        assertTrue(response.contains("$ref: \"#/components/schemas/NodeReportData\""), response);

        String data = AvailableNodesContractTest.schemaSection("NodeReportData");
        assertTrue(data.contains("required: [nodeId, workspaceCount, updatedAt]"), data);
        assertTrue(data.contains("format: date-time"), data);
        assertTrue(data.contains("Server time of the profile update"), data);
    }

    @Test
    void formerWorkspacesRouteStaysAbsent() {
        assertFalse(AvailableNodesContractTest.openapi().contains("\n  /workspaces:"),
                "the unreleased /workspaces route was replaced by /node");
    }

    // -------------------------------------------------------------- helpers

    private static NodeReportRequest request(WorkspaceDescriptor... workspaces) {
        NodeReportRequest request = new NodeReportRequest();
        request.setNodeId("winbox");
        request.setName("Render box");
        if (workspaces != null && workspaces.length > 0) {
            request.setWorkspaces(List.of(workspaces));
        }
        return request;
    }

    private static WorkspaceDescriptor descriptor(String id) {
        WorkspaceDescriptor descriptor = new WorkspaceDescriptor();
        descriptor.setId(id);
        return descriptor;
    }
}
