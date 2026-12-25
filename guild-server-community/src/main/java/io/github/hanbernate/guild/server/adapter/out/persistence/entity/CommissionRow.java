package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import lombok.Getter;
import lombok.Setter;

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
@Getter
@Setter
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
}
