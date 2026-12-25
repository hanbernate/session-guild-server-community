package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.validation.ValidAvailableNodesBom;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/**
 * Query for {@code POST /availableNodes}.
 *
 * <p>{@code bom} is required; the server does not provide a default tree.
 * Filters are ordinary fields outside the BOM.</p>
 */
@Getter
@Setter
@Schema(description = "On-demand query for available nodes and their workspaces")
public class AvailableNodesRequest {

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.NODE_ID_PATTERN, message = "nodeId has invalid syntax")
    @Schema(description = "Optional node id filter", example = "winbox")
    private String nodeId;

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.GROUP_ID_PATTERN, message = "group has invalid syntax")
    @Schema(description = "Optional group filter; only nodes in this group are returned",
            example = "render-team")
    private String group;

    @NotNull
    @ValidAvailableNodesBom
    @Schema(description = "Required jsonbom field selection tree; keys are response field names. "
            + "The server does not provide a default BOM.",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = """
                    {
                      "nodes": {
                        "id": "",
                        "name": "",
                        "description": "",
                        "groups": "",
                        "workspaces": {
                          "id": "",
                          "title": "",
                          "description": "",
                          "descriptionUpdatedAt": "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
                        }
                      }
                    }
                    """)
    private Bom bom;
}
