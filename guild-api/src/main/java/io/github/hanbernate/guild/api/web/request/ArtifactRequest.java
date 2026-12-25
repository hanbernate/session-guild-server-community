package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Artifact reference supplied in a report request. */
@Schema(description = "A reported artifact reference")
@Getter
@Setter
public class ArtifactRequest {

    @NotNull
    @Min(0)
    @Schema(description = "Zero-based index into the same report's files array", minimum = "0",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer file;

    @Schema(description = "Optional description", example = "主画面输出")
    private String description;

    public ArtifactRequest() {
    }
}
