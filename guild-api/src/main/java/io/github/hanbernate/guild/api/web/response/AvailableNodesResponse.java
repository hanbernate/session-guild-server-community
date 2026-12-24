package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /availableNodes}.
 *
 * <p>Payload is {@code data.nodes}; the jsonbom tree describes the {@link Data}
 * structure, not the envelope.</p>
 */
@Schema(description = "Available nodes and workspaces")
public class AvailableNodesResponse extends HttpResponse<AvailableNodesResponse.Data> {

    public AvailableNodesResponse() {
    }

    public AvailableNodesResponse(Data data) {
        super(data);
    }

    @Schema(name = "AvailableNodesData", description = "Available nodes payload")
    public static class Data {

        @BomMapping("nodes")
        @Schema(description = "Nodes trusted by the caller")
        private List<AvailableNode> nodes = new ArrayList<>();

        public Data() {
        }

        public Data(List<AvailableNode> nodes) {
            this.nodes = nodes == null ? new ArrayList<>() : new ArrayList<>(nodes);
        }

        public List<AvailableNode> getNodes() {
            return nodes;
        }

        public void setNodes(List<AvailableNode> nodes) {
            this.nodes = nodes == null ? new ArrayList<>() : new ArrayList<>(nodes);
        }
    }
}
