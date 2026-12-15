package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * One commission in a query result.
 *
 * <p>JavaBean shape with {@code @BomMapping} is deliberate: the query
 * orchestrator runs jsonbom against this type, so unselected fields stay null.
 * Wrapper types are used for every scalar so "not selected" is representable.
 * The HTTP adapter is the only place that turns this into a wire DTO.</p>
 */
public class CommissionView {

    @BomMapping("commissionId")
    private String commissionId;

    @BomMapping("status")
    private CommissionStatus status;

    @BomMapping("round")
    private Integer round;

    @BomMapping("summary")
    private String summary;

    @BomMapping("outcome")
    private CommissionOutcome outcome;

    @BomMapping(value = "artifacts", genericType = CommissionArtifactView.class)
    private List<CommissionArtifactView> artifacts = new ArrayList<>();

    @BomMapping(value = "files", genericType = CommissionFileView.class)
    private List<CommissionFileView> files = new ArrayList<>();

    @BomMapping("title")
    private String title;

    @BomMapping("group")
    private String groupId;

    @BomMapping("access")
    private CommissionAclView access;

    @BomMapping("checkedAt")
    private Long checkedAt;

    @BomMapping("missing")
    private Boolean missing;

    @BomMapping("code")
    private String code;

    @BomMapping("error")
    private String error;

    public CommissionView() {
    }

    public static CommissionView missing(String commissionId, String code, String error) {
        CommissionView view = new CommissionView();
        view.setCommissionId(commissionId);
        view.setMissing(true);
        view.setCode(code);
        view.setError(error);
        return view;
    }

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = commissionId;
    }

    public CommissionStatus getStatus() {
        return status;
    }

    public void setStatus(CommissionStatus status) {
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

    public CommissionOutcome getOutcome() {
        return outcome;
    }

    public void setOutcome(CommissionOutcome outcome) {
        this.outcome = outcome;
    }

    public List<CommissionArtifactView> getArtifacts() {
        return artifacts;
    }

    public void setArtifacts(List<CommissionArtifactView> artifacts) {
        this.artifacts = artifacts == null ? new ArrayList<>() : new ArrayList<>(artifacts);
    }

    public List<CommissionFileView> getFiles() {
        return files;
    }

    public void setFiles(List<CommissionFileView> files) {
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

    public CommissionAclView getAccess() {
        return access;
    }

    public void setAccess(CommissionAclView access) {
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
    public static CommissionAclView accessOf(CommissionAcl acl) {
        return acl == null ? null : new CommissionAclView(acl.owner(), acl.group(), acl.other());
    }
}
