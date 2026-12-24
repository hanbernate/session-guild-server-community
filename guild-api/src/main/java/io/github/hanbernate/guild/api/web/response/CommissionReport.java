package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/** One report event (including ask/accepted in-round events). */
@Schema(description = "Report event or latest report of a round")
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

    @Schema(description = "Suggested workspace ref when the receiver declines", example = "winbox/w-audio")
    @BomMapping("suggestedWorkspace")
    private String suggestedWorkspace;

    @Schema(description = "UTC ISO-8601 timestamp when the receiver updated the workspace description",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping("workspaceDescriptionUpdatedAt")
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

    public Integer getSeq() {
        return seq;
    }

    public void setSeq(Integer seq) {
        if (seq != null && seq < 1) {
            throw new IllegalArgumentException("report seq must be positive");
        }
        this.seq = seq;
    }

    public ReportOutcome getOutcome() {
        return outcome;
    }

    public void setOutcome(ReportOutcome outcome) {
        this.outcome = outcome;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary == null ? "" : summary;
    }

    public String getSuggestedWorkspace() {
        return suggestedWorkspace;
    }

    public void setSuggestedWorkspace(String suggestedWorkspace) {
        this.suggestedWorkspace = GuildIds.blankToNull(suggestedWorkspace);
    }

    public String getWorkspaceDescriptionUpdatedAt() {
        return workspaceDescriptionUpdatedAt;
    }

    public void setWorkspaceDescriptionUpdatedAt(String workspaceDescriptionUpdatedAt) {
        this.workspaceDescriptionUpdatedAt = GuildIds.blankToNull(workspaceDescriptionUpdatedAt);
    }

    public List<Artifact> getArtifacts() {
        return artifacts;
    }

    public void setArtifacts(List<Artifact> artifacts) {
        this.artifacts = artifacts == null ? new ArrayList<>() : new ArrayList<>(artifacts);
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }

    public Boolean getTruncated() {
        return truncated;
    }

    public void setTruncated(Boolean truncated) {
        this.truncated = truncated;
    }
}
