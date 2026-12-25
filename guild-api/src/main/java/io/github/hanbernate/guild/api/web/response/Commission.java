package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.model.ReportOutcome;
import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * One commission as returned by every read path. The shape is flat so the
 * plugin's {@code commissions} BOM maps directly onto it; there is no
 * server-only {@code currentRound} wrapper.
 */
@Schema(description = "One commission, shared by single and batch reads")
@Getter
@Setter
public class Commission {

    @Schema(description = "Commission id", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "q-1a2b3c4d")
    @BomMapping("commissionId")
    private String commissionId;

    @Schema(description = "Commission status; missing is only used for a batch failure item",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "completed")
    @BomMapping("status")
    private CommissionStatus status;

    @Schema(description = "Current round number", example = "1")
    @BomMapping("round")
    private Integer round;

    @Schema(description = "Latest report outcome", example = "completed")
    @BomMapping("outcome")
    private ReportOutcome outcome;

    @Schema(description = "Latest report summary", example = "渲染完成")
    @BomMapping("summary")
    private String summary;

    @Schema(description = "Artifact references into the latest report's files")
    @BomMapping("artifacts")
    private List<Artifact> artifacts = new ArrayList<>();

    @Schema(description = "Latest report file descriptors")
    @BomMapping("files")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Agent session title", example = "渲染预告片")
    @BomMapping("title")
    private String title;

    @Schema(description = "Effective receiving group", example = "render-team")
    @BomMapping("group")
    private String group;

    @Schema(description = "Commission ACL: three octal digits (owner, group, other)",
            example = "750")
    @BomMapping("access")
    private String access;

    @Schema(description = "Observation timestamp formatted by the BOM date pattern; default ISO-8601 UTC",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping(value = "checkedAt", valueHandler = DateTimeValueHandler.class)
    private String checkedAt;

    @Schema(description = "Error code for a batch failure item")
    @BomMapping("code")
    private String code;

    @Schema(description = "Error text for a batch failure item")
    @BomMapping("error")
    private String error;

    public Commission() {
    }

    /** Typed status alias retained for callers that prefer a helper. */
    public CommissionStatus statusValue() {
        return status;
    }

    /** A batch failure item: the id is known, the commission is not readable. */
    public static Commission missing(String commissionId, String code, String error) {
        Commission commission = new Commission();
        commission.setCommissionId(commissionId);
        commission.setStatus(CommissionStatus.MISSING);
        commission.setCode(code);
        commission.setError(error);
        return commission;
    }
}
