package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * First frame on {@code GET /events}.
 */
@Schema(description = "SSE ready frame")
public class ReadyEvent implements GuildEvent {

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Responding node")
    private NodeRef node;

    @Schema(description = "Free-form node description")
    private String description;

    public ReadyEvent() {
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

    @Override
    public String eventName() {
        return GuildEventType.READY.wireValue();
    }
}
