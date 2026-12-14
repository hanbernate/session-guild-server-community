package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.GuildIds;

/** One artifact location in an orchestration result or command. */
public record ArtifactRef(
        String path,
        String description,
        Boolean exists,
        Long bytes,
        Boolean directory
) {

    public ArtifactRef {
        path = GuildIds.requireNonBlank(path, "artifact path");
        if (bytes != null && bytes < 0) {
            throw new IllegalArgumentException("artifact bytes must not be negative");
        }
    }
}
