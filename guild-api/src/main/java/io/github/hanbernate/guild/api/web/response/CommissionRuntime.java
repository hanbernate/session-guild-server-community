package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.swagger.v3.oas.annotations.media.Schema;

/** Latest observed runtime state of the agent session. */
@Schema(description = "Observed runtime state")
@Getter
@Setter
public class CommissionRuntime {

    @Schema(description = "Whether the agent session is archived", example = "false")
    @BomMapping("archived")
    private Boolean archived;

    @Schema(description = "Whether the agent turn is running", example = "false")
    @BomMapping("running")
    private Boolean running;

    @Schema(description = "Whether the agent session is active", example = "true")
    @BomMapping("active")
    private Boolean active;

    @Schema(description = "Observation timestamp formatted by the BOM date pattern; default ISO-8601 UTC",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping(value = "checkedAt", valueHandler = DateTimeValueHandler.class)
    private String checkedAt;

    public CommissionRuntime() {
    }
}
