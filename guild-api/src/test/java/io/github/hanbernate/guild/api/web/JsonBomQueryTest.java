package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.web.response.AvailableNode;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.Workspace;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class JsonBomQueryTest {

    @Test
    void onlyRequestedFieldsAreMapped() {
        Bom workspaces = new Bom();
        workspaces.put("id", BomOrValue.EMPTY);
        workspaces.put("title", BomOrValue.EMPTY);
        workspaces.put("description", BomOrValue.EMPTY);
        workspaces.put("descriptionUpdatedAt", BomOrValue.EMPTY);

        Bom nodes = new Bom();
        nodes.put("id", BomOrValue.EMPTY);
        nodes.put("name", BomOrValue.EMPTY);
        nodes.put("groups", BomOrValue.EMPTY);
        nodes.put("workspaces", new BomOrValue(null, workspaces));

        Bom root = new Bom();
        root.put("nodes", new BomOrValue(null, nodes));

        AvailableNode node = new AvailableNode();
        node.setId("winbox");
        node.setName("Render box");
        node.setDescription("not requested");
        node.setGroups(List.of("render-team", "ops"));
        node.setWorkspaces(List.of(Workspace.of(
                "winbox", "abc", "Render workspace", "Render description",
                "2026-12-20T00:00:00.000Z"
        )));

        Map<String, Publisher<?>> models = Map.of("nodes", Flux.just(node));
        ReactorJsonBomMapper mapper = new ReactorJsonBomMapper();
        // The tree describes the payload, so jsonbom maps Data, not the envelope.
        Publisher<AvailableNodesResponse.Data> mapped = mapper.map(
                Mono.just(root), AvailableNodesResponse.Data.class, models
        );

        AvailableNodesResponse.Data data = Mono.from(mapped).block();
        assertNotNull(data);
        assertEquals(1, data.getNodes().size());
        assertEquals("winbox", data.getNodes().get(0).getId());
        assertEquals("Render box", data.getNodes().get(0).getName());
        assertNull(data.getNodes().get(0).getDescription());
        assertEquals(List.of("render-team", "ops"), data.getNodes().get(0).getGroups());
        assertEquals(1, data.getNodes().get(0).getWorkspaces().size());
        assertEquals("Render workspace",
                data.getNodes().get(0).getWorkspaces().get(0).getTitle());
        assertEquals("Render description",
                data.getNodes().get(0).getWorkspaces().get(0).getDescription());
        assertEquals("2026-12-20T00:00:00.000Z",
                data.getNodes().get(0).getWorkspaces().get(0).getDescriptionUpdatedAt());
        assertEquals("winbox/abc", data.getNodes().get(0).getWorkspaces().get(0).getId());
    }
}
