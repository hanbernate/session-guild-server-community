package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.response.Artifact;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /quests/{questId}/report}: the receiving node reports
 * one round over HTTP.
 *
 * <p>This is the uplink half of the receiver side; the downlink half is the
 * {@code task.*} / {@code blob.uploaded} events. Carries no session id: the
 * receiver is the one that owns the session, and the hub addresses it by
 * {@code questId}.</p>
 */
@Schema(description = "Report one quest round from the receiving node")
public class ReportQuestRequest {

    @Schema(description = "Quest id; the path parameter is authoritative")
    private String questId;

    @Schema(description = "Round being reported", example = "1")
    private Integer round;

    @Schema(description = "completed or declined", allowableValues = {"completed", "declined"})
    private String status;

    @Schema(description = "Report summary")
    private String summary;

    @Schema(description = "Artifact locations")
    private List<Artifact> artifacts = new ArrayList<>();

    @Schema(description = "Attachments uploaded to the hub; the reader pulls the bytes by digest")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Whether the receiver truncated the summary at its own limit")
    private Boolean truncated;

    public ReportQuestRequest() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
    }

    public Integer getRound() {
        return round;
    }

    public void setRound(Integer round) {
        if (round != null && round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        this.round = round;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (status != null) {
            QuestOutcome.fromWire(status);
        }
        this.status = status;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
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
