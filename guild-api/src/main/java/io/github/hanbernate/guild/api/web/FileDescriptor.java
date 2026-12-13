package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Metadata of one content-addressed file. Bytes are transferred separately.
 */
@Schema(description = "Content-addressed file descriptor")
public class FileDescriptor {

    @Schema(description = "sha256:<64 lowercase hex>",
            example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
    @BomMapping("digest")
    private String digest;

    @Schema(description = "Original file name", example = "frame.exr")
    @BomMapping("name")
    private String name;

    @Schema(description = "Exact byte length", example = "1048576")
    @BomMapping("bytes")
    private long bytes;

    public FileDescriptor() {
    }

    public FileDescriptor(String digest, String name, long bytes) {
        this.digest = GuildIds.requireDigest(digest);
        this.name = GuildIds.requireNonBlank(name, "file name");
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must not be negative");
        }
        this.bytes = bytes;
    }

    public String getDigest() {
        return digest;
    }

    public void setDigest(String digest) {
        this.digest = GuildIds.requireDigest(digest);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = GuildIds.requireNonBlank(name, "file name");
    }

    public long getBytes() {
        return bytes;
    }

    public void setBytes(long bytes) {
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must not be negative");
        }
        this.bytes = bytes;
    }
}
