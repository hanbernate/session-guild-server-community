package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * One workspace a node exposes to the Guild Server.
 *
 * <p>The shape mirrors the plugin's own {@code GET /workspaces} response:
 * {@code id} is the workspace id inside that node, {@code title} is display
 * text only. Paths are never sent.</p>
 */
@Getter
@Setter
@Schema(description = "One workspace exposed by a node")
public class WorkspaceDescriptor {

    @NotBlank
    @Pattern(regexp = ValidationUtils.WORKSPACE_ID_PATTERN, message = "workspace id has invalid syntax")
    @Schema(description = "Workspace id inside the node", example = "6b0e6f0e-...")
    private String id;

    @Size(max = 200)
    @Schema(description = "Display title", example = "渲染管线")
    private String title;

    @Size(max = 2048)
    @Schema(description = "Workspace description; empty when the node did not provide one",
            example = "视频渲染工作区")
    private String description;

    @PositiveOrZero
    @Schema(description = "Unix epoch milliseconds when the description was last changed",
            example = "1798000000000")
    private Long descriptionUpdatedAt;
}
