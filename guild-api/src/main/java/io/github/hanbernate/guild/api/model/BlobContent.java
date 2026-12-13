package io.github.hanbernate.guild.api.model;

import io.github.hanbernate.guild.api.GuildIds;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;

import java.util.Objects;

/**
 * One downloadable blob: metadata for the response headers plus the body
 * stream. The stream is deliberately kept lazy so a controller can set
 * {@code Content-Length} before subscribing.
 */
public record BlobContent(String digest, String fileName, long bytes, Flux<DataBuffer> body) {

    public BlobContent {
        digest = GuildIds.requireDigest(digest);
        fileName = fileName == null || fileName.isBlank() ? "blob" : fileName;
        if (bytes < 0) {
            throw new IllegalArgumentException("byte size must not be negative");
        }
        Objects.requireNonNull(body, "body");
    }
}
