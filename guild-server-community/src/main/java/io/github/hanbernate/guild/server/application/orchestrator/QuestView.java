package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * One quest in a query result.
 *
 * <p>JavaBean shape with {@code @BomMapping} is deliberate: the query
 * orchestrator runs jsonbom against this type, so unselected fields stay null.
 * Wrapper types are used for every scalar so "not selected" is representable.
 * The HTTP adapter is the only place that turns this into a wire DTO.</p>
 */
public class QuestView {

    @BomMapping("questId")
    private String questId;

    @BomMapping("status")
    private QuestStatus status;

    @BomMapping("round")
    private Integer round;

    @BomMapping("summary")
    private String summary;

    @BomMapping("outcome")
    private QuestOutcome outcome;

    @BomMapping(value = "artifacts", genericType = QuestArtifactView.class)
    private List<QuestArtifactView> artifacts = new ArrayList<>();

    @BomMapping(value = "files", genericType = QuestFileView.class)
    private List<QuestFileView> files = new ArrayList<>();

    @BomMapping("title")
    private String title;

    @BomMapping("group")
    private String groupId;

    @BomMapping("access")
    private QuestAclView access;

    @BomMapping("checkedAt")
    private Long checkedAt;

    @BomMapping("missing")
    private Boolean missing;

    @BomMapping("code")
    private String code;

    @BomMapping("error")
    private String error;

    public QuestView() {
    }

    public static QuestView missing(String questId, String code, String error) {
        QuestView view = new QuestView();
        view.setQuestId(questId);
        view.setMissing(true);
        view.setCode(code);
        view.setError(error);
        return view;
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId;
    }

    public QuestStatus getStatus() {
        return status;
    }

    public void setStatus(QuestStatus status) {
        this.status = status;
    }

    public Integer getRound() {
        return round;
    }

    public void setRound(Integer round) {
        this.round = round;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public QuestOutcome getOutcome() {
        return outcome;
    }

    public void setOutcome(QuestOutcome outcome) {
        this.outcome = outcome;
    }

    public List<QuestArtifactView> getArtifacts() {
        return artifacts;
    }

    public void setArtifacts(List<QuestArtifactView> artifacts) {
        this.artifacts = artifacts == null ? new ArrayList<>() : new ArrayList<>(artifacts);
    }

    public List<QuestFileView> getFiles() {
        return files;
    }

    public void setFiles(List<QuestFileView> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public QuestAclView getAccess() {
        return access;
    }

    public void setAccess(QuestAclView access) {
        this.access = access;
    }

    public Long getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Long checkedAt) {
        this.checkedAt = checkedAt;
    }

    public Boolean getMissing() {
        return missing;
    }

    public void setMissing(Boolean missing) {
        this.missing = missing;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    /** Convert the model ACL to the query view shape. */
    public static QuestAclView accessOf(QuestAcl acl) {
        return acl == null ? null : new QuestAclView(acl.owner(), acl.group(), acl.other());
    }
}
