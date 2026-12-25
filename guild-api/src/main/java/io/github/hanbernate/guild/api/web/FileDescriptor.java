package io.github.hanbernate.guild.api.web;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Metadata of one content-addressed file. Bytes are transferred separately.
 */
@Schema(description = "Content-addressed file descriptor")
@Getter
@Setter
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
        this.digest = digest;
        this.name = name;
        this.bytes = bytes;
    }
}
