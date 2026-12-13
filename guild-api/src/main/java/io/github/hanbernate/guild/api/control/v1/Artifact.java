package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A path produced on the contractor machine. Artifacts are metadata only.
 */
@Schema(description = "A reported artifact path")
public record Artifact(
        @Schema(description = "Absolute path on the contractor machine", example = "/work/out/frame.exr")
        String path,
        @Schema(description = "Optional description") String description,
        @Schema(description = "Whether the path exists at report time") Boolean exists,
        @Schema(description = "Size in bytes, if known") Long bytes,
        @Schema(description = "Whether the path is a directory") Boolean isDirectory
) {

    public Artifact {
        path = GuildIds.requireNonBlank(path, "artifact path");
        if (bytes != null && bytes < 0) {
            throw new IllegalArgumentException("artifact bytes must not be negative");
        }
    }
}
