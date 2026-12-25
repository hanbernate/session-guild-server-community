package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/**
 * One attachment descriptor passed between orchestration layers.
 *
 * <p>It is not a wire object: the web {@code FileDescriptor} maps to it and
 * back. The bytes are pulled separately by digest.</p>
 */
public record FileRef(String digest, String name, long bytes) {

    public FileRef {
        digest = ValidationUtils.requireDigest(digest);
        name = ValidationUtils.requireNonBlank(name, "file name");
        if (bytes < 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "file bytes must not be negative: " + bytes);
        }
    }
}
