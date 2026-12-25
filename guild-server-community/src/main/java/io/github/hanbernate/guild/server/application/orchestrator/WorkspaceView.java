package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.jsonbom.DateTimeValueHandler;
import io.github.hanbernate.jsonbom.api.BomMapping;

/**
 * One workspace in a discovery result. The BOM field {@code id} is the
 * workspace id inside the parent node; no node/workspace routing key is built.
 */
@Getter
@Setter
public class WorkspaceView {

    @BomMapping("id")
    private String id;

    @BomMapping("title")
    private String title;

    @BomMapping("description")
    private String description;

    @BomMapping(value = "descriptionUpdatedAt", valueHandler = DateTimeValueHandler.class)
    private String descriptionUpdatedAt;

    public WorkspaceView() {
    }

    public WorkspaceView(
            String workspaceId,
            String title,
            String description,
            String descriptionUpdatedAt
    ) {
        this.id = ValidationUtils.requireWorkspaceId(workspaceId);
        this.title = title == null ? "" : title;
        this.description = description == null ? "" : description;
        this.descriptionUpdatedAt = ValidationUtils.blankToNull(descriptionUpdatedAt);
    }

    public WorkspaceView(String workspaceId, String title) {
        this(workspaceId, title, "", null);
    }
}
