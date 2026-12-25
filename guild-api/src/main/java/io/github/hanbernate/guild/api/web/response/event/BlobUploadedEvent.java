package io.github.hanbernate.guild.api.web.response.event;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code blob.uploaded}: one attachment of a publish or append is available to
 * the receiving node.
 *
 * <p>This is a notification, not a fetch instruction: the receiver pulls the
 * bytes from the Guild Server by digest. The event names the file so the receiver can
 * match it to the commission it belongs to.</p>
 */
@Schema(description = "SSE blob.uploaded frame")
@Getter
@Setter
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

    @Override
    public String eventName() {
        return GuildEventType.BLOB_UPLOADED.wireValue();
    }
}
