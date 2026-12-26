package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * jsonbom projection of {@code POST /availableNodes}: only requested fields are
 * populated, scalar lists use a leaf marker, object lists use a nested tree and
 * date leaves are formatted by {@code DateTimeValueHandler}.
 */
class JsonBomQueryTest {

    private static final Instant UPDATED_AT = Instant.parse("2026-12-20T00:00:00Z");

    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    @Test
    void onlyRequestedFieldsAreMapped() {
        Bom root = read("""
                {"nodes":{"id":"","name":"","groups":"","workspaces":{
                  "id":"","title":"","description":"","descriptionUpdatedAt":""}}}
                """);

        AvailableNode node = node();

        AvailableNodesResponse.Data data = map(root, node);

        assertEquals(1, data.getNodes().size());
        AvailableNode mapped = data.getNodes().get(0);
        assertEquals("winbox", mapped.getId());
        assertEquals("Render box", mapped.getName());
        assertNull(mapped.getDescription());
        assertEquals(List.of("render-team", "ops"), mapped.getGroups());
        assertEquals(1, mapped.getWorkspaces().size());
        Workspace workspace = mapped.getWorkspaces().get(0);
        assertEquals("abc", workspace.getId());
        assertEquals("Render pipeline", workspace.getTitle());
        assertEquals("Video rendering workspace", workspace.getDescription());
        // Blank date leaf falls back to ISO_INSTANT (fractional seconds omitted when zero).
        assertEquals("2026-12-20T00:00:00Z", workspace.getDescriptionUpdatedAt());
    }

    @Test
    void scalarListIsSelectedWithALeafAndObjectListWithANestedTree() {
        Bom groupsOnly = read("""
                {"nodes":{"id":"","groups":""}}
                """);

        AvailableNodesResponse.Data data = map(groupsOnly, node());

        AvailableNode mapped = data.getNodes().get(0);
        assertEquals(List.of("render-team", "ops"), mapped.getGroups());
        assertTrue(mapped.getWorkspaces() == null || mapped.getWorkspaces().isEmpty());
        assertNull(mapped.getName());
    }

    @Test
    void dateLeafAcceptsPatternsEpochTokensAndIsoDefault() {
        AvailableNode source = node();

        AvailableNodesResponse.Data pattern = map(read("""
                {"nodes":{"workspaces":{"descriptionUpdatedAt":"yyyy-MM-dd'T'HH:mm:ss.SSSXXX"}}}
                """), source);
        assertEquals("2026-12-20T00:00:00.000Z",
                pattern.getNodes().get(0).getWorkspaces().get(0).getDescriptionUpdatedAt());

        AvailableNodesResponse.Data epochMillis = map(read("""
                {"nodes":{"workspaces":{"descriptionUpdatedAt":"epochMillis"}}}
                """), source);
        assertEquals(Long.toString(UPDATED_AT.toEpochMilli()),
                epochMillis.getNodes().get(0).getWorkspaces().get(0).getDescriptionUpdatedAt());

        AvailableNodesResponse.Data epochSeconds = map(read("""
                {"nodes":{"workspaces":{"descriptionUpdatedAt":"epochSeconds"}}}
                """), source);
        assertEquals(Long.toString(UPDATED_AT.getEpochSecond()),
                epochSeconds.getNodes().get(0).getWorkspaces().get(0).getDescriptionUpdatedAt());

        AvailableNodesResponse.Data iso = map(read("""
                {"nodes":{"workspaces":{"descriptionUpdatedAt":""}}}
                """), source);
        assertEquals("2026-12-20T00:00:00Z",
                iso.getNodes().get(0).getWorkspaces().get(0).getDescriptionUpdatedAt());
    }

    @Test
    void workspaceWithoutDateKeepsANullTimestamp() {
        Workspace workspace = Workspace.of("abc", "Render pipeline");
        assertNull(workspace.getDescriptionUpdatedAt());
        assertEquals("", workspace.getDescription());
    }

    private static Bom read(String json) {
        try {
            return JSON.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static AvailableNode node() {
        AvailableNode node = new AvailableNode();
        node.setId("winbox");
        node.setName("Render box");
        node.setDescription("not requested");
        node.setGroups(List.of("render-team", "ops"));
        node.setWorkspaces(List.of(Workspace.of(
                "abc", "Render pipeline", "Video rendering workspace",
                "2026-12-20T00:00:00Z")));
        return node;
    }

    private static AvailableNodesResponse.Data map(Bom root, AvailableNode node) {
        ReactorJsonBomMapper mapper = new ReactorJsonBomMapper();
        // The tree describes the payload, so jsonbom maps Data, not the envelope.
        Publisher<AvailableNodesResponse.Data> mapped = mapper.map(
                Mono.just(root), AvailableNodesResponse.Data.class,
                Map.of("nodes", Flux.just(node)));
        AvailableNodesResponse.Data data = Mono.from(mapped).block();
        assertNotNull(data);
        return data;
    }
}
