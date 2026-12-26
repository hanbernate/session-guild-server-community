package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract of the pure discovery assembler: the group filter is resolved after
 * the independent node/group reads (repositories ignore it), workspaces nest
 * under their parent node, and a node without workspaces still exposes an
 * empty list. IO, ACL and liveness filtering belong to the repository read.
 */
class NodeDiscoveryServiceContractTest {

    private static NodeDiscoveryService service() {
        return ServiceImplementations.require(NodeDiscoveryService.class);
    }

    @Test
    void everyNodeIsReturnedWithoutFilters() {
        AvailableNodesResult result = service().assemble(
                new NodeQueryFilter(null, null),
                List.of(node("winbox", List.of("render-team")), node("other", List.of("ops"))),
                List.of());

        assertEquals(2, result.getNodes().size());
    }

    @Test
    void theGroupFilterKeepsOnlyNodesOfThatGroup() {
        AvailableNodesResult result = service().assemble(
                new NodeQueryFilter(null, "render-team"),
                List.of(
                        node("winbox", List.of("render-team", "ops")),
                        node("other", List.of("ops")),
                        node("lonely", List.of())),
                List.of());

        assertEquals(1, result.getNodes().size());
        assertEquals("winbox", result.getNodes().get(0).getId());
        assertEquals(List.of("render-team", "ops"), result.getNodes().get(0).getGroups());
    }

    @Test
    void workspacesNestUnderTheirParentNode() {
        AvailableNodesResult result = service().assemble(
                new NodeQueryFilter(null, null),
                List.of(node("winbox", List.of("render-team")), node("other", List.of("ops"))),
                List.of(
                        workspace("winbox", "abc", "Render pipeline"),
                        workspace("other", "def", "Audio desk"),
                        workspace("orphan", "zzz", "not in the node read")));

        assertEquals(2, result.getNodes().size());
        NodeView winbox = result.getNodes().get(0);
        NodeView other = result.getNodes().get(1);
        assertEquals("winbox", winbox.getId());

        assertEquals(1, winbox.getWorkspaces().size());
        assertEquals("abc", winbox.getWorkspaces().get(0).getId());
        assertEquals("Render pipeline", winbox.getWorkspaces().get(0).getTitle());

        assertEquals(1, other.getWorkspaces().size());
        assertEquals("def", other.getWorkspaces().get(0).getId());
        assertEquals("Audio desk", other.getWorkspaces().get(0).getTitle());
    }

    @Test
    void aNodeWithoutWorkspacesExposesAnEmptyListNotNull() {
        AvailableNodesResult result = service().assemble(
                new NodeQueryFilter(null, null),
                List.of(node("winbox", List.of("render-team"))),
                List.of());

        assertEquals(1, result.getNodes().size());
        NodeView node = result.getNodes().get(0);
        assertNotNull(node.getWorkspaces());
        assertTrue(node.getWorkspaces().isEmpty());
    }

    @Test
    void filteringNeverDropsTheSelectedNodeFields() {
        AvailableNodesResult result = service().assemble(
                new NodeQueryFilter("winbox", "render-team"),
                List.of(
                        node("winbox", List.of("render-team")),
                        node("other", List.of("ops"))),
                List.of(workspace("winbox", "abc", "Render pipeline")));

        assertEquals(1, result.getNodes().size());
        NodeView node = result.getNodes().get(0);
        assertEquals("winbox", node.getId());
        assertEquals("Render box", node.getName());
        assertEquals("a worker", node.getDescription());
        assertEquals(List.of("render-team"), node.getGroups());
        assertEquals(1, node.getWorkspaces().size());
    }

    // -------------------------------------------------------------- helpers

    private static NodeProjection node(String id, List<String> groups) {
        return new NodeProjection(id, "Render box", "a worker", groups);
    }

    private static WorkspaceProjection workspace(String nodeId, String id, String title) {
        return new WorkspaceProjection(nodeId, id, title, "a workspace",
                "2026-12-20T00:00:00Z");
    }
}
