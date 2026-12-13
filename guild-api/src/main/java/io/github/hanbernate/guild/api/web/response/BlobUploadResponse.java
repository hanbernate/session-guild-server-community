package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of {@code POST /blobs}.
 */
@Schema(description = "Content-addressed file stored")
public class BlobUploadResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Computed digest",
            example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
    private String digest;

    @Schema(description = "Stored byte length")
    private long bytes;

    public BlobUploadResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
    }

    public String getDigest() {
        return digest;
    }

    public void setDigest(String digest) {
        this.digest = GuildIds.requireDigest(digest);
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
