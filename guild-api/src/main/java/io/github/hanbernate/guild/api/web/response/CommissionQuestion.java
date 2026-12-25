package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/** The current pending question of a commission round. */
@Schema(description = "Current pending question")
@Getter
@Setter
public class CommissionQuestion {

    @Schema(description = "Question text", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "请确认是否继续")
    @BomMapping("text")
    private String text;

    @Schema(description = "Question timestamp, Unix epoch milliseconds",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "1798000000000")
    @BomMapping("askedAt")
    private Long askedAt;

    public CommissionQuestion() {
    }
}
