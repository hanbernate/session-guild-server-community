package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of workspace discovery.
 *
 * <p>Result of discovery. The HTTP adapter maps it onto the wire
 * {@code AvailableNodesResponse.Data} with the caller's BOM; admin queries may
 * target this shared node shape directly.</p>
 */
@Getter
@Setter
public class AvailableNodesResult {

    @BomMapping("nodes")
    private List<NodeView> nodes = new ArrayList<>();

    public AvailableNodesResult() {
    }

    public AvailableNodesResult(List<NodeView> nodes) {
        setNodes(nodes);
    }
}
