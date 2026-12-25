package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/** One report event (including ask/accepted in-round events). */
@Schema(description = "Report event or latest report of a round")
@Getter
@Setter
public class CommissionReport {

    @Schema(description = "Report sequence within the round (the plugin's reportSeq)",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "5")
    @BomMapping("seq")
    private Integer seq;

    @Schema(description = "Report outcome (the plugin's status)", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "completed")
    @BomMapping("outcome")
    private ReportOutcome outcome;

    @Schema(description = "Report summary (fallback text)", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "渲染完成")
    @BomMapping("summary")
    private String summary;

    @Schema(description = "Suggested target node when the receiver declines", example = "winbox")
    @BomMapping("suggestedNodeId")
    private String suggestedNodeId;

    @Schema(description = "Suggested workspace id inside that node", example = "w-audio")
    @BomMapping("suggestedWorkspaceId")
    private String suggestedWorkspaceId;

    @Schema(description = "Timestamp formatted by the BOM date pattern; default ISO-8601 UTC",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping(value = "workspaceDescriptionUpdatedAt", valueHandler = DateTimeValueHandler.class)
    private String workspaceDescriptionUpdatedAt;

    @Schema(description = "Artifact references into this report's files array")
    @BomMapping("artifacts")
    private List<Artifact> artifacts = new ArrayList<>();

    @Schema(description = "File transfer descriptors")
    @BomMapping("files")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Whether the summary was truncated", example = "false")
    @BomMapping("truncated")
    private Boolean truncated;

    public CommissionReport() {
    }
}
