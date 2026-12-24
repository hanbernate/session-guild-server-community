package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.web.response.CommissionReport;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /commissions/{commissionId}/report}: the receiving node reports
 * one report event over HTTP.
 *
 * <p>The path parameter is authoritative for the commission id; the request carries
 * the round and the report event. {@code question} and {@code acceptance} are server
 * state and are not accepted here.</p>
 */
@Schema(description = "Report one report event from the receiving node")
public class ReportCommissionRequest {

    @Schema(description = "Round being reported", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer round;

    @Schema(description = "Report event, including outcome, summary, optional full text and artifacts",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private CommissionReport report;

    public ReportCommissionRequest() {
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

    public CommissionReport getReport() {
        return report;
    }

    public void setReport(CommissionReport report) {
        this.report = report;
    }
}
