package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Admin field selection over the shared {@link NodeView}/{@link WorkspaceView}
 * shape: the browser composes one BOM from the fields each component needs,
 * the server populates only those keys and there is no server-side default
 * BOM. Admin-only fields ({@code enabled}, {@code origin}, {@code worker},
 * {@code available}, {@code reported}, {@code publicKeyFingerprint},
 * {@code profileUpdatedAt}) are selectable exactly like plugin fields, and
 * date leaves follow the caller's pattern.
 */
class AdminBomSelectionTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    private final ReactorJsonBomMapper mapper = new ReactorJsonBomMapper();

    @Test
    void adminFieldsAreDeclaredOnTheSharedNodeShape() throws Exception {
        for (String field : List.of(
                "id", "name", "description", "groups", "workspaces",
                "enabled", "origin", "worker", "available", "reported",
                "publicKeyFingerprint", "profileUpdatedAt")) {
            BomMapping mapping = NodeView.class.getDeclaredField(field)
                    .getAnnotation(BomMapping.class);
            assertNotNull(mapping, "NodeView." + field + " must be BOM-selectable");
            assertEquals(field, mapping.value());
        }
        BomMapping workspaceDate = WorkspaceView.class
                .getDeclaredField("descriptionUpdatedAt").getAnnotation(BomMapping.class);
        assertNotNull(workspaceDate);
        assertEquals("descriptionUpdatedAt", workspaceDate.value());
    }

    @Test
    void onlyTheSelectedAdminFieldsArePopulated() {
        Bom root = bom("""
                {"nodes":{
                  "id":"","enabled":"","origin":"","worker":"","available":"","reported":"",
                  "publicKeyFingerprint":"",
                  "profileUpdatedAt":"yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                  "workspaces":{"id":"","descriptionUpdatedAt":"epochMillis"}}}
                """);

        NodeView mapped = map(root).getNodes().get(0);

        assertEquals("winbox", mapped.getId());
        assertEquals(Boolean.TRUE, mapped.getEnabled());
        assertEquals(Boolean.TRUE, mapped.getOrigin());
        assertEquals(Boolean.FALSE, mapped.getWorker());
        assertEquals(Boolean.TRUE, mapped.getAvailable());
        assertEquals(Boolean.FALSE, mapped.getReported());
        assertEquals("sha256:fp", mapped.getPublicKeyFingerprint());
        // Date leaves are formatted by the caller's pattern, in UTC.
        assertEquals("2026-12-20T00:00:00.000Z", mapped.getProfileUpdatedAt());

        assertEquals(1, mapped.getWorkspaces().size());
        WorkspaceView workspace = mapped.getWorkspaces().get(0);
        assertEquals("abc", workspace.getId());
        assertEquals(Long.toString(1798000000000L), workspace.getDescriptionUpdatedAt());

        // Everything outside the BOM stays unpopulated.
        assertNull(mapped.getName());
        assertNull(mapped.getDescription());
        assertTrue(mapped.getGroups() == null || mapped.getGroups().isEmpty());
        assertNull(workspace.getTitle());
    }

    @Test
    void aPluginShapedSelectionLeavesTheAdminFieldsUnselected() {
        Bom root = bom("""
                {"nodes":{"id":"","name":"","groups":"",
                  "workspaces":{"id":"","title":""}}}
                """);

        NodeView mapped = map(root).getNodes().get(0);

        assertEquals("winbox", mapped.getId());
        assertEquals("Render box", mapped.getName());
        assertEquals(List.of("render-team"), mapped.getGroups());
        assertEquals("abc", mapped.getWorkspaces().get(0).getId());
        assertEquals("Render pipeline", mapped.getWorkspaces().get(0).getTitle());

        assertNull(mapped.getEnabled());
        assertNull(mapped.getOrigin());
        assertNull(mapped.getWorker());
        assertNull(mapped.getAvailable());
        assertNull(mapped.getReported());
        assertNull(mapped.getPublicKeyFingerprint());
        assertNull(mapped.getProfileUpdatedAt());
    }

    @Test
    void selectionNeverFillsFieldsTheCallerDidNotAskFor() {
        // No server default: a minimal BOM yields a minimal payload.
        NodeView mapped = map(bom("{\"nodes\":{\"id\":\"\"}}")).getNodes().get(0);

        assertEquals("winbox", mapped.getId());
        assertNull(mapped.getName());
        assertNull(mapped.getDescription());
        assertNull(mapped.getEnabled());
        assertNull(mapped.getPublicKeyFingerprint());
        assertNull(mapped.getProfileUpdatedAt());
        assertTrue(mapped.getWorkspaces() == null || mapped.getWorkspaces().isEmpty());
    }

    // -------------------------------------------------------------- helpers

    private AvailableNodesResult map(Bom root) {
        AvailableNodesResult result = Mono.from(mapper.map(
                Mono.just(root),
                AvailableNodesResult.class,
                Map.of("nodes", Flux.just(node())))).block();
        assertNotNull(result);
        return result;
    }

    private static NodeView node() {
        NodeView node = new NodeView();
        node.setId("winbox");
        node.setName("Render box");
        node.setDescription("a worker");
        node.setGroups(List.of("render-team"));
        node.setEnabled(true);
        node.setOrigin(true);
        node.setWorker(false);
        node.setAvailable(true);
        node.setReported(false);
        node.setPublicKeyFingerprint("sha256:fp");
        node.setProfileUpdatedAt("2026-12-20T00:00:00Z");

        WorkspaceView workspace = new WorkspaceView();
        workspace.setId("abc");
        workspace.setTitle("Render pipeline");
        workspace.setDescription("video");
        workspace.setDescriptionUpdatedAt("1798000000000");
        node.setWorkspaces(List.of(workspace));
        return node;
    }

    private static Bom bom(String json) {
        try {
            return JSON.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
