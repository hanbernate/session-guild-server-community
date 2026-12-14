package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.GuildIds;

/** Stored attachment reference returned by the blob orchestrator. */
public record BlobRef(String digest, long bytes) {

    public BlobRef {
        digest = GuildIds.requireDigest(digest);
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must not be negative: " + bytes);
        }
    }
}
