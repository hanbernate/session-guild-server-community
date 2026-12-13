package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A path produced on the contractor machine. Artifacts are metadata only.
 */
@Schema(description = "A reported artifact path")
public class Artifact {

    @Schema(description = "Absolute path on the contractor machine", example = "/work/out/frame.exr")
    private String path;

    @Schema(description = "Optional description")
    private String description;

    @Schema(description = "Whether the path exists at report time")
    private Boolean exists;

    @Schema(description = "Size in bytes, if known")
    private Long bytes;

    @Schema(description = "Whether the path is a directory")
    private Boolean isDirectory;

    public Artifact() {
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = GuildIds.requireNonBlank(path, "artifact path");
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getExists() {
        return exists;
    }

    public void setExists(Boolean exists) {
        this.exists = exists;
    }

    public Long getBytes() {
        return bytes;
    }

    public void setBytes(Long bytes) {
        if (bytes != null && bytes < 0) {
            throw new IllegalArgumentException("artifact bytes must not be negative");
        }
        this.bytes = bytes;
    }

    public Boolean getIsDirectory() {
        return isDirectory;
    }

    public void setIsDirectory(Boolean isDirectory) {
        this.isDirectory = isDirectory;
    }
}
