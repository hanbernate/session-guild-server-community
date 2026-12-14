package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.api.web.QuestAccess;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * One quest as returned by every read path.
 *
 * <p>This is the single quest shape: {@code GET /quests/{questId}} returns it as
 * {@code data}, and {@code POST /quests} returns a list of it. Callers parse one
 * object, not one per endpoint.</p>
 *
 * <p>It also represents a failed batch item: {@code status="missing"} and the
 * item-level {@code code}/{@code error} are set, while the surrounding envelope
 * stays successful (the query worked).</p>
 */
@Schema(description = "One quest, shared by single and batch reads")
public class Quest {

    @Schema(description = "Quest id")
    @BomMapping("questId")
    private String questId;

    @Schema(description = "in_progress, completed, declined, or missing for a batch error",
            allowableValues = {"in_progress", "completed", "declined", "missing"})
    @BomMapping("status")
    private String status;

    @Schema(description = "Current round", example = "1")
    @BomMapping("round")
    private Integer round;

    @Schema(description = "Current round summary")
    @BomMapping("summary")
    private String summary;

    @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"})
    @BomMapping("outcome")
    private String outcome;

    @Schema(description = "Artifact paths")
    @BomMapping("artifacts")
    private List<Artifact> artifacts = new ArrayList<>();

    @Schema(description = "Report attachments; the reader pulls the bytes by digest")
    @BomMapping("files")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Contractor session title")
    @BomMapping("title")
    private String title;

    @Schema(description = "Receiving group")
    @BomMapping("group")
    private String group;

    @Schema(description = "Quest ACL")
    @BomMapping("access")
    private QuestAccess access;

    @Schema(description = "Whether the contractor session is archived")
    @BomMapping("archived")
    private Boolean archived;

    @Schema(description = "Whether the contractor turn is running")
    @BomMapping("running")
    private Boolean running;

    @Schema(description = "Whether the contractor session is active")
    @BomMapping("active")
    private Boolean active;

    @Schema(description = "Observation timestamp, Unix epoch milliseconds")
    @BomMapping("checkedAt")
    private Long checkedAt;

    @Schema(description = "Hub extension: summary was truncated at the storage limit")
    @BomMapping("truncated")
    private Boolean truncated;

    @Schema(description = "Hub relay metadata")
    @BomMapping("relay")
    private RelayInfo relay;

    @Schema(description = "Error code for a batch failure item")
    @BomMapping("code")
    private String code;

    @Schema(description = "Error text for a batch failure item")
    @BomMapping("error")
    private String error;

    public Quest() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = GuildIds.requireQuestId(questId);
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = GuildIds.requireNonBlank(status, "status");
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

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        if (outcome != null) {
            QuestOutcome.fromWire(outcome);
        }
        this.outcome = outcome;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public QuestAccess getAccess() {
        return access;
    }

    public void setAccess(QuestAccess access) {
        this.access = access;
    }

    public Boolean getArchived() {
        return archived;
    }

    public void setArchived(Boolean archived) {
        this.archived = archived;
    }

    public Boolean getRunning() {
        return running;
    }

    public void setRunning(Boolean running) {
        this.running = running;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Long getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Long checkedAt) {
        if (checkedAt != null && checkedAt < 0) {
            throw new IllegalArgumentException("checkedAt must not be negative");
        }
        this.checkedAt = checkedAt;
    }

    public Boolean getTruncated() {
        return truncated;
    }

    public void setTruncated(Boolean truncated) {
        this.truncated = truncated;
    }

    public RelayInfo getRelay() {
        return relay;
    }

    public void setRelay(RelayInfo relay) {
        this.relay = relay;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = GuildIds.blankToNull(code);
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = GuildIds.blankToNull(error);
    }

    /** Typed view for a real status; {@code null} for the literal {@code missing}. */
    public QuestStatus statusValue() {
        return QuestStatus.fromWireOrNull(status);
    }

    public QuestOutcome outcomeValue() {
        return QuestOutcome.fromWireOrNull(outcome);
    }

    /** A batch failure item: the id is known, the quest is not readable. */
    public static Quest missing(String questId, String code, String error) {
        Quest quest = new Quest();
        quest.setQuestId(questId);
        quest.setStatus("missing");
        quest.setCode(code);
        quest.setError(error);
        return quest;
    }
}
