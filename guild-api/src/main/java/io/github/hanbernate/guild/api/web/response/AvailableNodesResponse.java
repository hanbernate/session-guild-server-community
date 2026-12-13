package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /availableNodes}, mapped by jsonbom.
 */
@Schema(description = "Available nodes and workspaces")
public class AvailableNodesResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @BomMapping("nodes")
    @Schema(description = "Nodes trusted by the caller")
    private List<AvailableNode> nodes = new ArrayList<>();

    public AvailableNodesResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
    }

    public List<AvailableNode> getNodes() {
        return nodes;
    }

    public void setNodes(List<AvailableNode> nodes) {
        this.nodes = nodes == null ? new ArrayList<>() : new ArrayList<>(nodes);
    }
}
