package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.response.Artifact;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code commission.reported} frame relayed to the initiating node.
 */
@Schema(description = "SSE commission.reported frame")
public class CommissionReportedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "commission.reported")
    private String type = GuildEventType.COMMISSION_REPORTED.wireValue();

    @Schema(description = "Commission id")
    private String commissionId;

    @Schema(description = "Reported round", example = "1")
    private int round;

    @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"})
    private String status;

    @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"})
    private String outcome;

    @Schema(description = "Report summary")
    private String summary;

    @Schema(description = "Artifact paths")
    private List<Artifact> artifacts = new ArrayList<>();

    @Schema(description = "Report attachments; the reader pulls the bytes by digest")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Report timestamp, Unix epoch milliseconds")
    private Long reportedAt;

    @Schema(description = "Guild Server extension: summary was truncated")
    private Boolean truncated;

    public CommissionReportedEvent() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (type == null || type.isBlank()) {
            this.type = GuildEventType.COMMISSION_REPORTED.wireValue();
            return;
        }
        if (!GuildEventType.COMMISSION_REPORTED.wireValue().equals(type)) {
            throw new IllegalArgumentException("unexpected event type: " + type);
        }
        this.type = type;
    }

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = GuildIds.requireCommissionId(commissionId);
    }

    public int getRound() {
        return round;
    }

    public void setRound(int round) {
        if (round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        this.round = round;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = GuildIds.requireNonBlank(status, "status");
        CommissionOutcome.fromWire(status);
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        if (outcome != null) {
            CommissionOutcome.fromWire(outcome);
        }
        this.outcome = outcome;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary == null ? "" : summary;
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

    public Long getReportedAt() {
        return reportedAt;
    }

    public void setReportedAt(Long reportedAt) {
        if (reportedAt != null && reportedAt < 0) {
            throw new IllegalArgumentException("reportedAt must not be negative");
        }
        this.reportedAt = reportedAt;
    }

    public Boolean getTruncated() {
        return truncated;
    }

    public void setTruncated(Boolean truncated) {
        this.truncated = truncated;
    }

    @Override
    public String eventName() {
        return type;
    }
}
