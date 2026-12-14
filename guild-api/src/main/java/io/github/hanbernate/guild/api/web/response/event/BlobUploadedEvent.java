package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code blob.uploaded}: one attachment of a publish or append is available to
 * the receiving node.
 *
 * <p>The hub keeps no artifact store and exposes no download route, so this is
 * a notification, not a fetch instruction: the hub hands the bytes to the
 * target node itself. The event names the file so the receiver can match it to
 * the quest it belongs to.</p>
 */
@Schema(description = "SSE blob.uploaded frame")
public class BlobUploadedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "blob.uploaded")
    private String type = GuildEventType.BLOB_UPLOADED.wireValue();

    @Schema(description = "Content digest of the uploaded bytes",
            example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
    private String digest;

    @Schema(description = "Original file name", example = "frame.exr")
    private String name;

    @Schema(description = "Exact byte length", example = "1048576")
    private long bytes;

    public BlobUploadedEvent() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (!GuildEventType.BLOB_UPLOADED.wireValue().equals(type)) {
            throw new IllegalArgumentException("unexpected event type: " + type);
        }
        this.type = type;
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
            throw new IllegalArgumentException("bytes must not be negative: " + bytes);
        }
        this.bytes = bytes;
    }

    @Override
    public String eventName() {
        return GuildEventType.BLOB_UPLOADED.wireValue();
    }
}
