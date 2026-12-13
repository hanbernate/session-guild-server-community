package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Objects;

/**
 * Response of {@code GET /workspaces}.
 */
@Schema(description = "Workspaces visible to the caller")
public record ListWorkspacesResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Responding node") NodeRef node,
        @Schema(description = "Workspaces") List<Workspace> workspaces
) {

    public ListWorkspacesResponse {
        Objects.requireNonNull(node, "node");
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        workspaces = List.copyOf(workspaces == null ? List.of() : workspaces);
    }
}
