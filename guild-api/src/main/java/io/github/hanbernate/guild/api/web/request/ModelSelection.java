package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Optional per-session model selection.
 *
 * <p>The field is named {@code reasoning_effort} because that is the exact
 * wire name; it does not have a Jackson annotation.</p>
 */
@Schema(description = "Optional model selection for the contractor session")
public class ModelSelection {

    @Schema(description = "Provider id", example = "opencode-go")
    private String provider;

    @Schema(description = "Model id", example = "deepseek-v4.1-flash")
    private String model;

    @Schema(name = "reasoning_effort", description = "Reasoning effort id")
    private String reasoning_effort;

    public ModelSelection() {
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = GuildIds.blankToNull(provider);
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = GuildIds.blankToNull(model);
    }

    public String getReasoning_effort() {
        return reasoning_effort;
    }

    public void setReasoning_effort(String reasoning_effort) {
        this.reasoning_effort = GuildIds.blankToNull(reasoning_effort);
    }

    /** Validate the provider/model pair after Jackson has populated the bean. */
    public void validate() {
        if ((provider == null) != (model == null)) {
            throw new IllegalArgumentException("provider and model must be supplied together");
        }
        if (reasoning_effort != null && provider == null) {
            throw new IllegalArgumentException("reasoning_effort requires provider and model");
        }
    }

    public boolean isEmpty() {
        return provider == null;
    }
}
