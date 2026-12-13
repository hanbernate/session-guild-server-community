package io.github.hanbernate.guild.api.control.v1;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Optional node counts on the authenticated health response.
 */
@Schema(description = "Registered node counts")
public record NodeCounts(
        @Schema(description = "Total registered nodes", example = "3") int total,
        @Schema(description = "Nodes with a live link", example = "2") int online,
        @Schema(description = "Nodes currently offline", example = "1") int offline
) {

    public NodeCounts {
        if (total < 0 || online < 0 || offline < 0) {
            throw new IllegalArgumentException("node counts must not be negative");
        }
    }
}
