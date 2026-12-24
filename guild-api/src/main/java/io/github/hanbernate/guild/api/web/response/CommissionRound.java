package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.model.Acceptance;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/** Current-round state exposed on a commission. */
@Schema(description = "Current commission round")
public class CommissionRound {

    @Schema(description = "Round number", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @BomMapping("round")
    private Integer round;

    @Schema(description = "Whether this round has been accepted", example = "accepted")
    @BomMapping("acceptance")
    private Acceptance acceptance;

    @Schema(description = "Current pending question, if any")
    @BomMapping("question")
    private CommissionQuestion question;

    @Schema(description = "Latest report in this round, if any")
    @BomMapping("latestReport")
    private CommissionReport latestReport;

    public CommissionRound() {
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

    public Acceptance getAcceptance() {
        return acceptance;
    }

    public void setAcceptance(Acceptance acceptance) {
        this.acceptance = acceptance;
    }

    public CommissionQuestion getQuestion() {
        return question;
    }

    public void setQuestion(CommissionQuestion question) {
        this.question = question;
    }

    public CommissionReport getLatestReport() {
        return latestReport;
    }

    public void setLatestReport(CommissionReport latestReport) {
        this.latestReport = latestReport;
    }
}
