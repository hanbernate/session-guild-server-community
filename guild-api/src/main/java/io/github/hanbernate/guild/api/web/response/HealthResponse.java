package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Minimal liveness response.
 *
 * <p>This is not a health check of remote nodes. It exists so a peer can prove
 * that its signature is accepted and that the process is answering; node
 * availability is derived from the link, never from this route.</p>
 */
@Schema(description = "Basic liveness response")
public class HealthResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Responding node")
    private NodeRef node;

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
}
