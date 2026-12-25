package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.ArrayList;
import java.util.List;

/** One report event supplied by the receiving node. */
@Schema(description = "Report event")
@Getter
@Setter
public class CommissionReportRequest {

    @Min(1)
    @NotNull
    @Schema(description = "Report sequence within the round (the plugin's reportSeq)",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "5")
    private Integer seq;

    @NotNull
    @Schema(description = "Report outcome (the plugin's status)", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "completed")
    private ReportOutcome outcome;

    @NotNull
    @Schema(description = "Report summary (fallback text)", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "渲染完成")
    private String summary;

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.NODE_ID_PATTERN,
            message = "suggestedNodeId has invalid syntax")
    @Schema(description = "Suggested target node when the receiver declines", example = "winbox")
    private String suggestedNodeId;

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.WORKSPACE_ID_PATTERN,
            message = "suggestedWorkspaceId has invalid syntax")
    @Schema(description = "Suggested workspace id inside that node", example = "w-audio")
    private String suggestedWorkspaceId;

    @PositiveOrZero
    @Schema(description = "Unix epoch milliseconds when the receiver updated the workspace description",
            example = "1798000000000")
    private Long workspaceDescriptionUpdatedAt;

    @Valid
    @Schema(description = "Artifact references into this report's files array")
    private List<ArtifactRequest> artifacts = new ArrayList<>();

    @Valid
    @Schema(description = "File transfer descriptors")
    private List<FileDescriptorRequest> files = new ArrayList<>();

    @Schema(description = "Whether the summary was truncated", example = "false")
    private Boolean truncated;

    public CommissionReportRequest() {
    }
}
