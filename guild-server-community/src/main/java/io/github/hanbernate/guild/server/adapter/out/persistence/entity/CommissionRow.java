package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;

/**
 * Flat row of the commission query join.
 *
 * <p>{@code @BomMapping} names the request key; {@code @Column} names the
 * result column. Only requested columns are selected by {@code CommissionBomDao};
 * unselected fields stay null.</p>
 */
@Table(name = "guild_commission")
public class CommissionRow {

    @BomMapping("commissionId")
    @Column(name = "commission_id")
    private String commissionId;

    @BomMapping("status")
    @Column(name = "status")
    private String status;

    @BomMapping("round")
    @Column(name = "round_no")
    private Integer roundNo;

    @BomMapping("summary")
    @Column(name = "summary")
    private String summary;

    @BomMapping("outcome")
    @Column(name = "outcome")
    private String outcome;

    @BomMapping("artifacts")
    @Column(name = "artifacts_json")
    private String artifactsJson;

    @BomMapping("files")
    @Column(name = "files_json")
    private String filesJson;

    @BomMapping("title")
    @Column(name = "title")
    private String title;

    @BomMapping("group")
    @Column(name = "group_id")
    private String groupId;

    @BomMapping("access")
    @Column(name = "access_mode")
    private String accessMode;

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = commissionId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getRoundNo() {
        return roundNo;
    }

    public void setRoundNo(Integer roundNo) {
        this.roundNo = roundNo;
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
        this.outcome = outcome;
    }

    public String getArtifactsJson() {
        return artifactsJson;
    }

    public void setArtifactsJson(String artifactsJson) {
        this.artifactsJson = artifactsJson;
    }

    public String getFilesJson() {
        return filesJson;
    }

    public void setFilesJson(String filesJson) {
        this.filesJson = filesJson;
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

    public String getAccessMode() {
        return accessMode;
    }

    public void setAccessMode(String accessMode) {
        this.accessMode = accessMode;
    }
}
