package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Authenticated health response used by the plugin's doctor and
 * by the hub's node link.
 */
@Schema(description = "Authenticated node health")
public class HealthResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "This node")
    private NodeRef node;

    @Schema(description = "Free-form node description")
    private String description;

    @Schema(description = "Implementation marker", example = "guild-server-community")
    private String plugin;

    @Schema(description = "Optional node counts")
    private NodeCounts nodes;

    public HealthResponse() {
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

    public NodeRef getNode() {
        return node;
    }

    public void setNode(NodeRef node) {
        if (node == null) {
            throw new IllegalArgumentException("node must not be null");
        }
        this.node = node;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPlugin() {
        return plugin;
    }

    public void setPlugin(String plugin) {
        this.plugin = plugin;
    }

    public NodeCounts getNodes() {
        return nodes;
    }

    public void setNodes(NodeCounts nodes) {
        this.nodes = nodes;
    }
}
