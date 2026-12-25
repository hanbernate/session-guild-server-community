package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Minimal node identity used in responses and SSE frames.
 */
@Schema(description = "A guild node reference")
@Getter
@Setter
public class NodeRef {

    @Schema(description = "Registered node id", example = "guild-hub")
    private String id;

    @Schema(description = "Human-readable node name", example = "Community Guild")
    private String name;

    public NodeRef() {
    }
}
