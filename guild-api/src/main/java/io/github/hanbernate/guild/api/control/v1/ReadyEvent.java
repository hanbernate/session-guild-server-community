package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

/**
 * First frame on {@code GET /events}.
 */
@Schema(description = "SSE ready frame")
public record ReadyEvent(
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Responding node") NodeRef node,
        @Schema(description = "Capabilities") Capabilities capabilities
) implements GuildEvent {

    public ReadyEvent {
        Objects.requireNonNull(node, "node");
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
    }

    @Override
    public String eventName() {
        return GuildEventType.READY.wireValue();
    }
}
