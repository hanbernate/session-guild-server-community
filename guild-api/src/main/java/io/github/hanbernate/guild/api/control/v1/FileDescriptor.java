package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Metadata of one content-addressed file. Bytes are transferred separately.
 */
@Schema(description = "Content-addressed file descriptor")
public record FileDescriptor(
        @Schema(description = "sha256:<64 lowercase hex>", example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
        String digest,
        @Schema(description = "Original file name", example = "frame.exr") String name,
        @Schema(description = "Exact byte length", example = "1048576") long bytes
) {

    public FileDescriptor {
        digest = GuildIds.requireDigest(digest);
        name = GuildIds.requireNonBlank(name, "file name");
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must not be negative");
        }
    }
}
