package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.WorkspaceKey;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

/**
 * One workspace exposed by a worker node.
 *
 * <p>{@code id} is the routing key {@code nodeId/remoteId}. {@code nodeId},
 * {@code nodeName} and {@code remoteId} are hub extensions; a direct peer may
 * return only {@code id} and {@code title}.</p>
 */
@Schema(description = "A workspace exposed by a guild node")
public record Workspace(
        @Schema(description = "Routing key nodeId/remoteId", example = "winbox/6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
        String id,
        @Schema(description = "Display title", example = "Rendering pipeline") String title,
        @Schema(description = "Worker node id", example = "winbox") String nodeId,
        @Schema(description = "Worker node name", example = "Render box") String nodeName,
        @Schema(description = "Workspace id inside the worker", example = "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
        String remoteId
) {

    public Workspace {
        id = GuildIds.requireNonBlank(id, "workspace id");
        title = title == null ? "" : title;
        if (nodeId != null) {
            GuildIds.requireNodeId(nodeId);
        }
        if (remoteId != null) {
            GuildIds.requireWorkspaceRemoteId(remoteId);
        }
        if (nodeId != null && remoteId != null && !id.equals(nodeId + "/" + remoteId)) {
            throw new IllegalArgumentException("workspace id does not match nodeId/remoteId: " + id);
        }
    }

    public static Workspace of(String nodeId, String nodeName, String remoteId, String title) {
        return new Workspace(
                GuildIds.workspaceId(nodeId, remoteId),
                title,
                nodeId,
                nodeName,
                remoteId
        );
    }

    public WorkspaceKey key() {
        return GuildIds.parseWorkspaceId(id);
    }

    public static Workspace fromKey(WorkspaceKey key, String nodeName, String title) {
        Objects.requireNonNull(key, "key");
        return of(key.nodeId(), nodeName, key.remoteId(), title);
    }
}
