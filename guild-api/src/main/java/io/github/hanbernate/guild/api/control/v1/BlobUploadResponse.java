package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of {@code POST /blobs}.
 */
@Schema(description = "Content-addressed file stored")
public record BlobUploadResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Computed digest", example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
        String digest,
        @Schema(description = "Stored byte length") long bytes
) {

    public BlobUploadResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        digest = GuildIds.requireDigest(digest);
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must not be negative");
        }
    }
}
