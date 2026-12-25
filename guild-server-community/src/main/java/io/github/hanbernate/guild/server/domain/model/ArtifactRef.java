package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** One artifact reference in an orchestration result or command. */
public record ArtifactRef(
        int file,
        String description
) {

    public ArtifactRef {
        if (file < 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "artifact file must not be negative");
        }
    }
}
