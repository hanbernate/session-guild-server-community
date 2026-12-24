package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/** The current pending question of a commission round. */
@Schema(description = "Current pending question")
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

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = GuildIds.requireNonBlank(text, "question text");
    }

    public Long getAskedAt() {
        return askedAt;
    }

    public void setAskedAt(Long askedAt) {
        if (askedAt != null && askedAt < 0) {
            throw new IllegalArgumentException("askedAt must not be negative");
        }
        this.askedAt = askedAt;
    }
}
