package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JSR303 field constraints of the two snapshot/discovery request DTOs. These
 * are the frozen wire rules for {@code POST /availableNodes} and
 * {@code POST /node}; the HTTP layer must answer 400 {@code request} for every
 * violation reported here.
 */
class NodeEndpointsRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    @BeforeAll
    static void openValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    // ------------------------------------------------------- availableNodes

    @Test
    void bomIsRequiredAndMustContainANodesObject() {
        AvailableNodesRequest request = new AvailableNodesRequest();
        assertEquals(Set.of("bom"), fields(validator.validate(request)));

        request.setBom(new Bom());
        assertEquals(Set.of("bom"), fields(validator.validate(request)));

        request.setBom(bom("{\"nodes\":\"\"}"));
        assertEquals(Set.of("bom"), fields(validator.validate(request)), "nodes must be an object");

        request.setBom(bom("{\"groups\":\"\"}"));
        assertEquals(Set.of("bom"), fields(validator.validate(request)), "nodes must be present");

        request.setBom(bom("{\"nodes\":{\"id\":\"\",\"workspaces\":{\"id\":\"\"}}}"));
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void filtersAreOptionalButMustBeSyntacticallyValid() {
        AvailableNodesRequest request = new AvailableNodesRequest();
        request.setBom(bom("{\"nodes\":{\"id\":\"\"}}"));

        request.setNodeId("   ");
        request.setGroup("  ");
        assertTrue(validator.validate(request).isEmpty(), "blank filters are just absent");

        request.setNodeId("winbox");
        request.setGroup("render-team");
        assertTrue(validator.validate(request).isEmpty());

        request.setNodeId("bad node");
        assertEquals(Set.of("nodeId"), fields(validator.validate(request)));

        request.setNodeId("winbox/extra");
        assertEquals(Set.of("nodeId"), fields(validator.validate(request)));

        request.setNodeId("winbox");
        request.setGroup("bad group!");
        assertEquals(Set.of("group"), fields(validator.validate(request)));
    }

    // --------------------------------------------------------------- /node

    @Test
    void snapshotRequiresNodeIdNameAndWorkspaceList() {
        NodeReportRequest request = new NodeReportRequest();
        Set<String> fields = fields(validator.validate(request));
        assertTrue(fields.contains("nodeId"), String.valueOf(fields));
        assertTrue(fields.contains("name"), String.valueOf(fields));
        assertTrue(fields.contains("workspaces"), String.valueOf(fields));

        request.setNodeId("hub-dev");
        request.setName("Dev box");
        request.setWorkspaces(List.of());
        assertTrue(validator.validate(request).isEmpty(), "an empty snapshot is a legal snapshot");

        request.setNodeId("bad node");
        assertEquals(Set.of("nodeId"), fields(validator.validate(request)));
        request.setNodeId("hub-dev");

        request.setName("  ");
        assertEquals(Set.of("name"), fields(validator.validate(request)));
        request.setName("x".repeat(201));
        assertEquals(Set.of("name"), fields(validator.validate(request)));
        request.setName("Dev box");

        request.setDescription("d".repeat(2049));
        assertEquals(Set.of("description"), fields(validator.validate(request)));
        request.setDescription(null);
    }

    @Test
    void workspaceDescriptorsCarryIdsTitlesAndEpochMillis() {
        NodeReportRequest request = validSnapshot();

        WorkspaceDescriptor descriptor = request.getWorkspaces().get(0);
        descriptor.setId("bad id");
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
        descriptor.setId("winbox/abc");
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
        descriptor.setId("6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11");

        descriptor.setTitle("t".repeat(201));
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
        descriptor.setTitle("Render");

        descriptor.setDescription("d".repeat(2049));
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
        descriptor.setDescription(null);

        descriptor.setDescriptionUpdatedAt(-1L);
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
        descriptor.setDescriptionUpdatedAt(0L);
        descriptor.setDescriptionUpdatedAt(1798000000000L);
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void workspaceIdsAreUniqueInsideOneSnapshot() {
        NodeReportRequest request = validSnapshot();
        request.getWorkspaces().add(workspace("def"));

        assertTrue(validator.validate(request).isEmpty());

        request.getWorkspaces().add(workspace("abc"));
        Set<ConstraintViolation<NodeReportRequest>> violations = validator.validate(request);
        assertEquals(1, violations.size(), () -> violations.toString());
        assertTrue(violations.iterator().next().getMessage().contains("unique"),
                violations.iterator().next().getMessage());
    }

    @Test
    void workspaceSnapshotIsBounded() {
        NodeReportRequest request = validSnapshot();
        request.setWorkspaces(java.util.stream.IntStream.range(0, 500)
                .mapToObj(index -> workspace("w" + index))
                .collect(Collectors.toList()));
        assertTrue(validator.validate(request).isEmpty());

        request.setWorkspaces(java.util.stream.IntStream.range(0, 501)
                .mapToObj(index -> workspace("w" + index))
                .collect(Collectors.toList()));
        assertEquals(Set.of("workspaces"), fields(validator.validate(request)));
    }

    // -------------------------------------------------------------- helpers

    private static NodeReportRequest validSnapshot() {
        NodeReportRequest request = new NodeReportRequest();
        request.setNodeId("hub-dev");
        request.setName("Dev box");
        request.setWorkspaces(new java.util.ArrayList<>(List.of(workspace("abc"))));
        return request;
    }

    private static WorkspaceDescriptor workspace(String id) {
        WorkspaceDescriptor descriptor = new WorkspaceDescriptor();
        descriptor.setId(id);
        descriptor.setTitle("Render");
        return descriptor;
    }

    private static Bom bom(String json) {
        try {
            return JSON.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** The violated top-level request field; class-level rules report {@code ""}. */
    private static Set<String> fields(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
                .map(violation -> {
                    Path path = violation.getPropertyPath();
                    java.util.Iterator<Path.Node> nodes = path.iterator();
                    return nodes.hasNext() ? nodes.next().getName() : "";
                })
                .collect(Collectors.toSet());
    }
}
