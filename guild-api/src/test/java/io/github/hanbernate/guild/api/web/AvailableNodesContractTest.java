package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.validation.ValidAvailableNodesBom;
import io.github.hanbernate.guild.api.validation.ValidAvailableNodesBomValidator;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@code POST /availableNodes} selection contract: {@code bom} is required,
 * must contain a nested {@code nodes} object, and the normative OpenAPI document
 * carries the same shape.
 */
class AvailableNodesContractTest {

    private final ValidAvailableNodesBomValidator validator =
            new ValidAvailableNodesBomValidator();

    // ------------------------------------------------------------ BOM shape

    @Test
    void bomMustBePresentAndContainANodesObject() {
        Bom nodes = new Bom();
        nodes.put("id", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("nodes", new BomOrValue(null, nodes));

        // null is left to @NotNull; everything else is checked here.
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid(root, null));

        assertFalse(validator.isValid(new Bom(), null), "an empty BOM has no selection");
        assertFalse(validator.isValid(only("groups"), null), "nodes must be present");
        Bom leafNodes = new Bom();
        leafNodes.put("nodes", BomOrValue.EMPTY);
        assertFalse(validator.isValid(leafNodes, null), "nodes must be an object, not a leaf");
    }

    @Test
    void bomConstraintDeclaresItsDefaultMessage() throws Exception {
        var field = io.github.hanbernate.guild.api.web.request.AvailableNodesRequest.class
                .getDeclaredField("bom");
        ValidAvailableNodesBom annotation = field.getAnnotation(ValidAvailableNodesBom.class);
        assertNotNull(annotation);
        assertTrue(annotation.message().contains("nodes"), annotation.message());
    }

    // --------------------------------------------------------------- OpenAPI

    @Test
    void openapiDeclaresTheAvailableNodesEndpointAndEnvelope() {
        String section = pathSection("/availableNodes");

        assertTrue(section.contains("operationId: availableNodes"), section);
        assertTrue(section.contains("requestBody:"), section);
        assertTrue(section.contains("required: true"), section);
        assertTrue(section.contains("$ref: \"#/components/schemas/AvailableNodesRequest\""), section);
        assertTrue(section.contains("$ref: \"#/components/schemas/AvailableNodesResponse\""), section);
        assertTrue(section.contains("\"400\":"), section);
        assertTrue(section.contains("\"401\":"), section);
        assertTrue(section.contains("\"403\":"), section);
    }

    @Test
    void openapiAvailableNodesRequestRequiresTheBomAndKeepsFiltersOutsideOfIt() {
        String section = schemaSection("AvailableNodesRequest");

        assertTrue(section.contains("required: [bom]"), section);
        assertTrue(section.contains("nodeId:"), section);
        assertTrue(section.contains("group:"), section);
        assertTrue(section.contains("bom:"), section);
        assertTrue(section.contains("minProperties: 1"), section);
        assertTrue(section.contains("pattern: \"^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$\""), section);
        assertTrue(section.contains("yyyy-MM-dd'T'HH:mm:ss.SSSXXX"), section);
        assertTrue(section.contains("The server has no default BOM"), section);
    }

    @Test
    void openapiAvailableNodesResponseNestsWorkspacesUnderEachNode() {
        assertTrue(schemaSection("AvailableNodesResponse")
                .contains("$ref: \"#/components/schemas/AvailableNodesData\""));

        String data = schemaSection("AvailableNodesData");
        assertTrue(data.contains("required: [nodes]"), data);
        assertTrue(data.contains("$ref: \"#/components/schemas/AvailableNode\""), data);

        String node = schemaSection("AvailableNode");
        assertTrue(node.contains("required: [id, name]"), node);
        assertTrue(node.contains("$ref: \"#/components/schemas/Workspace\""), node);
        assertTrue(node.contains("groups:"), node);

        String workspace = schemaSection("Workspace");
        assertTrue(workspace.contains("required: [id, title]"), workspace);
        assertTrue(workspace.contains("descriptionUpdatedAt:"), workspace);
        // Workspaces never repeat the owning node: no nodeId/nodeName property.
        assertFalse(workspace.contains("nodeId:"), workspace);
        assertFalse(workspace.contains("nodeName:"), workspace);
    }

    // -------------------------------------------------------------- helpers

    private static Bom only(String key) {
        Bom bom = new Bom();
        bom.put(key, BomOrValue.EMPTY);
        return bom;
    }

    static String openapi() {
        try (InputStream stream = AvailableNodesContractTest.class
                .getClassLoader()
                .getResourceAsStream("openapi/guild-control-v1.yaml")) {
            assertNotNull(stream, "openapi/guild-control-v1.yaml must be on the classpath");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** The {@code paths} entry block for one path key. */
    static String pathSection(String path) {
        return section(openapi(), "  " + path + ":\n", "^  /\\S");
    }

    /** The {@code components.schemas} block for one schema name. */
    static String schemaSection(String name) {
        return section(openapi(), "    " + name + ":\n", "^    \\S");
    }

    private static String section(String text, String startMarker, String nextLineRegex) {
        int start = text.indexOf("\n" + startMarker);
        assertTrue(start >= 0, "missing section " + startMarker.trim());
        int from = start + 1 + startMarker.length();
        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile(nextLineRegex, java.util.regex.Pattern.MULTILINE)
                        .matcher(text);
        int end = matcher.find(from) ? matcher.start() : text.length();
        return text.substring(start + 1, end);
    }
}
