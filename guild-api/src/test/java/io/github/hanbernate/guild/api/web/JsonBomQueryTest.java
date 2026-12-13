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
import static org.junit.jupiter.api.Assertions.assertNull;

class JsonBomQueryTest {

    @Test
    void onlyRequestedFieldsAreMapped() {
        Bom workspaces = new Bom();
        workspaces.put("id", BomOrValue.EMPTY);
        workspaces.put("title", BomOrValue.EMPTY);

        Bom nodes = new Bom();
        nodes.put("id", BomOrValue.EMPTY);
        nodes.put("name", BomOrValue.EMPTY);
        nodes.put("workspaces", new BomOrValue(null, workspaces));

        Bom root = new Bom();
        root.put("nodes", new BomOrValue(null, nodes));

        AvailableNode node = new AvailableNode();
        node.setId("winbox");
        node.setName("Render box");
        node.setDescription("not requested");
        node.setWorkspaces(List.of(Workspace.of(
                "winbox", "Render box", "abc", "Render workspace"
        )));

        Map<String, Publisher<?>> models = Map.of("nodes", Flux.just(node));
        ReactorJsonBomMapper mapper = new ReactorJsonBomMapper();
        Publisher<AvailableNodesResponse> mapped = mapper.map(
                Mono.just(root), AvailableNodesResponse.class, models
        );

        AvailableNodesResponse response = Mono.from(mapped).block();
        assertEquals(1, response.getNodes().size());
        assertEquals("winbox", response.getNodes().get(0).getId());
        assertEquals("Render box", response.getNodes().get(0).getName());
        assertNull(response.getNodes().get(0).getDescription());
        assertEquals(1, response.getNodes().get(0).getWorkspaces().size());
        assertEquals("Render workspace",
                response.getNodes().get(0).getWorkspaces().get(0).getTitle());
        assertNull(response.getNodes().get(0).getWorkspaces().get(0).getNodeId());
    }
}
