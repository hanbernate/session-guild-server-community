package io.github.hanbernate.guild.api.control.v1;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Advertised capabilities. The plugin reads {@code files} and the three file
 * limits before it uploads anything; the other fields are informational.
 */
@Schema(description = "Capabilities advertised by a node")
public record Capabilities(
        @Schema(description = "Whether content-addressed file transfer is available") Boolean files,
        @Schema(description = "Maximum bytes per file", example = "67108864") Long maxFileBytes,
        @Schema(description = "Maximum number of files in one request", example = "100") Integer maxFilesPerSet,
        @Schema(description = "Maximum total bytes in one request", example = "268435456") Long maxFileSetBytes,
        @Schema(description = "Operating system", example = "linux") String os,
        @Schema(description = "CPU architecture", example = "amd64") String arch
) {

    public Capabilities {
        if (maxFileBytes != null && maxFileBytes < 0) {
            throw new IllegalArgumentException("maxFileBytes must not be negative");
        }
        if (maxFilesPerSet != null && maxFilesPerSet < 0) {
            throw new IllegalArgumentException("maxFilesPerSet must not be negative");
        }
        if (maxFileSetBytes != null && maxFileSetBytes < 0) {
            throw new IllegalArgumentException("maxFileSetBytes must not be negative");
        }
    }

    public boolean filesEnabled() {
        return Boolean.TRUE.equals(files);
    }
}
