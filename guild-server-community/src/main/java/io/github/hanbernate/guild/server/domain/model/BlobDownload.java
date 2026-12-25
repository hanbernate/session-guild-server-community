package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;

/**
 * One downloadable attachment returned by an edition.
 *
 * <p>Metadata travels in response headers; {@link #body()} is the file itself.
 * The body is streamed, never accumulated in memory by the API module.</p>
 *
 * @param fileName original file name reported by the uploader
 * @param digest   {@code sha256:<hex>} computed by the Guild Server
 * @param byteSize stored byte length
 * @param body     file bytes
 */
public record BlobDownload(String fileName, String digest, long byteSize, Flux<DataBuffer> body) {

    public BlobDownload {
        fileName = ValidationUtils.requireNonBlank(fileName, "fileName");
        digest = ValidationUtils.requireDigest(digest);
        if (byteSize < 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "byteSize must not be negative: " + byteSize);
        }
        body = body == null ? Flux.empty() : body;
    }
}
