package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A reference to one file in the same report. Artifacts are metadata only.
 */
@Schema(description = "A reported artifact reference")
public class Artifact {

    @Schema(description = "Zero-based index into the same report's files array", minimum = "0",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @BomMapping("file")
    private Integer file;

    @Schema(description = "Optional description", example = "主画面输出")
    @BomMapping("description")
    private String description;

    public Artifact() {
    }

    public Integer getFile() {
        return file;
    }

    public void setFile(Integer file) {
        if (file != null && file < 0) {
            throw new IllegalArgumentException("artifact file must not be negative");
        }
        this.file = file;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
