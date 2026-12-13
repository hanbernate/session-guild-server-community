package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Optional per-session model selection.
 *
 * <p>The component is named {@code reasoning_effort} because that is the exact
 * wire name; record components are serialized without extra annotations.</p>
 */
@Schema(description = "Optional model selection for the contractor session")
public record ModelSelection(
        @Schema(description = "Provider id", example = "opencode-go") String provider,
        @Schema(description = "Model id", example = "deepseek-v4.1-flash") String model,
        @Schema(name = "reasoning_effort", description = "Reasoning effort id") String reasoning_effort
) {

    public ModelSelection {
        provider = GuildIds.blankToNull(provider);
        model = GuildIds.blankToNull(model);
        reasoning_effort = GuildIds.blankToNull(reasoning_effort);
        if ((provider == null) != (model == null)) {
            throw new IllegalArgumentException("provider and model must be supplied together");
        }
        if (reasoning_effort != null && provider == null) {
            throw new IllegalArgumentException("reasoning_effort requires provider and model");
        }
    }

    /** Idiomatic Java accessor for the snake_case wire component. */
    public String reasoningEffort() {
        return reasoning_effort;
    }

    public boolean isEmpty() {
        return provider == null;
    }
}
