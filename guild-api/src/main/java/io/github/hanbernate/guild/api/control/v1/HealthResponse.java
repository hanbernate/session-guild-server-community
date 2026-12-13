package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

/**
 * Authenticated health/capabilities response used by the plugin's doctor and
 * by the hub's node link.
 */
@Schema(description = "Authenticated node health and capabilities")
public record HealthResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "This node") NodeRef node,
        @Schema(description = "Capabilities") Capabilities capabilities,
        @Schema(description = "Implementation marker", example = "guild-server-community") String plugin,
        @Schema(description = "Optional node counts") NodeCounts nodes
) {

    public HealthResponse {
        Objects.requireNonNull(node, "node");
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
    }
}
