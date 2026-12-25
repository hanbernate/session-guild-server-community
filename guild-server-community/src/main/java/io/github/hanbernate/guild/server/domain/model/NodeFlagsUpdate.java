package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** Partial role/enabled update; null fields mean "keep the current value". */
public record NodeFlagsUpdate(
        String nodeId,
        Boolean enabled,
        Boolean origin,
        Boolean worker
) {

    public NodeFlagsUpdate {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        if (enabled == null && origin == null && worker == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "at least one of enabled/origin/worker is required");
        }
    }
}
