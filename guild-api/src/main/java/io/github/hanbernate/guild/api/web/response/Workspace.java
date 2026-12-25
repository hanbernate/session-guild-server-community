package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One workspace exposed by a worker node.
 *
 * <p>A workspace belongs to the node that lists it, so node identity lives on
 * {@link AvailableNode}, not here. {@code id} is only the workspace id inside
 * that worker; it is never combined with the node id.</p>
 */
@Schema(description = "A workspace exposed by a guild node")
@Getter
@Setter
public class Workspace {

    @Schema(description = "Workspace id inside its parent node",
            example = "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    @BomMapping("id")
    private String id;

    @Schema(description = "Display title", example = "Rendering pipeline")
    @BomMapping("title")
    private String title;

    @Schema(description = "Workspace description", example = "Video rendering workspace")
    @BomMapping("description")
    private String description;

    @Schema(description = "Timestamp formatted by the BOM date pattern; default ISO-8601 UTC",
            example = "2026-12-20T00:00:00.000Z")
    @BomMapping(value = "descriptionUpdatedAt", valueHandler = DateTimeValueHandler.class)
    private String descriptionUpdatedAt;

    public Workspace() {
    }

    public static Workspace of(String workspaceId, String title) {
        return of(workspaceId, title, "", null);
    }

    public static Workspace of(
            String workspaceId,
            String title,
            String description,
            String descriptionUpdatedAt
    ) {
        Workspace workspace = new Workspace();
        workspace.setId(ValidationUtils.requireWorkspaceId(workspaceId));
        workspace.setTitle(title);
        workspace.setDescription(description);
        workspace.setDescriptionUpdatedAt(descriptionUpdatedAt);
        return workspace;
    }
}
