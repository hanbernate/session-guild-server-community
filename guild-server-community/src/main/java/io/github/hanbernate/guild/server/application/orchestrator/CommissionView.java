package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * One commission in a query result.
 *
 * <p>Application read model and target of the interface-BOM → upstream-BOM
 * transformation. The HTTP adapter maps it onto the flat wire {@code Commission}
 * with the interface BOM.</p>
 */
@Getter
@Setter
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
    private ReportOutcome outcome;

    @BomMapping("artifacts")
    private List<CommissionArtifactView> artifacts = new ArrayList<>();

    @BomMapping("files")
    private List<CommissionFileView> files = new ArrayList<>();

    @BomMapping("title")
    private String title;

    @BomMapping("group")
    private String group;

    @BomMapping("access")
    private String access;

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
        view.setStatus(CommissionStatus.MISSING);
        view.setMissing(true);
        view.setCode(code);
        view.setError(error);
        return view;
    }

}
