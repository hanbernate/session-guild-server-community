package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/** Stored attachment reference returned by the blob orchestrator. */
public record BlobRef(String digest, long bytes) {

    public BlobRef {
        digest = ValidationUtils.requireDigest(digest);
        if (bytes < 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "bytes must not be negative: " + bytes);
        }
    }
}
