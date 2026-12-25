package io.github.hanbernate.guild.api.web;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.RoutingSource;
import io.swagger.v3.oas.annotations.media.Schema;

/** Why a remote target was selected and how the selection was made. */
@Schema(description = "Remote routing metadata")
@Getter
@Setter
public class RoutingInfo {

    @Schema(description = "Why this target workspace or node was selected",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "用户选择了渲染工作区")
    private String reason;

    @Schema(description = "How the target was chosen", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "user_selected")
    private RoutingSource source;

    public RoutingInfo() {
    }
}
