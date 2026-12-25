package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** Partial update of a node's enabled/origin/worker flags. */
public record UpdateNodeCommand(
        String nodeId,
        Boolean enabled,
        Boolean origin,
        Boolean worker
) {

    public UpdateNodeCommand {
        if (enabled == null && origin == null && worker == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "at least one of enabled/origin/worker is required");
        }
    }
}
