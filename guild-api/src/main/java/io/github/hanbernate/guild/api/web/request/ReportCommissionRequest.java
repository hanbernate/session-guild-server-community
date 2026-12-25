package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request of {@code POST /commissions/{commissionId}/report}: the receiving node reports
 * one report event over HTTP.
 *
 * <p>The path parameter is authoritative for the commission id; the request carries
 * the round and the report event. {@code question} and {@code acceptance} are server
 * state and are not accepted here.</p>
 */
@Schema(description = "Report one report event from the receiving node")
@Getter
@Setter
public class ReportCommissionRequest {

    @Min(1)
    @NotNull
    @Schema(description = "Round being reported", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer round;

    @NotNull
    @Valid
    @Schema(description = "Report event, including outcome, summary, optional full text and artifacts",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private CommissionReportRequest report;

    public ReportCommissionRequest() {
    }
}
