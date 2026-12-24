package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.api.web.CommissionAccess;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One commission as returned by every read path.
 *
 * <p>Only the current round is exposed: its acceptance, current pending
 * question and latest report live under {@code currentRound}. Historical
 * rounds are not part of this response.</p>
 *
 * <p>It also represents a failed batch item: {@code status="missing"} and the
 * item-level {@code code}/{@code error} are set, while the surrounding envelope
 * stays successful (the query worked).</p>
 */
@Schema(description = "One commission, shared by single and batch reads; only the current round is exposed")
public class Commission {

    @Schema(description = "Commission id", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "q-1a2b3c4d")
    @BomMapping("commissionId")
    private String commissionId;

    @Schema(description = "Commission status; missing is only used for a batch failure item",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "completed")
    @BomMapping("status")
    private CommissionStatus status;

    @Schema(description = "Current round; null for a missing batch item")
    @BomMapping("currentRound")
    private CommissionRound currentRound;

    @Schema(description = "Agent session title", example = "渲染预告片")
    @BomMapping("title")
    private String title;

    @Schema(description = "Receiving group", example = "render-team")
    @BomMapping("group")
    private String group;

    @Schema(description = "Commission ACL")
    @BomMapping("access")
    private CommissionAccess access;

    @Schema(description = "Latest observed runtime state")
    @BomMapping("runtime")
    private CommissionRuntime runtime;

    @Schema(description = "Error code for a batch failure item")
    @BomMapping("code")
    private String code;

    @Schema(description = "Error text for a batch failure item")
    @BomMapping("error")
    private String error;

    public Commission() {
    }

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = GuildIds.requireCommissionId(commissionId);
    }

    public CommissionStatus getStatus() {
        return status;
    }

    public void setStatus(CommissionStatus status) {
        this.status = status;
    }

    public CommissionRound getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(CommissionRound currentRound) {
        this.currentRound = currentRound;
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

    public CommissionAccess getAccess() {
        return access;
    }

    public void setAccess(CommissionAccess access) {
        this.access = access;
    }

    public CommissionRuntime getRuntime() {
        return runtime;
    }

    public void setRuntime(CommissionRuntime runtime) {
        this.runtime = runtime;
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
