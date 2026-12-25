package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;

/**
 * Flat row of a {@code guild_workspace} discovery read.
 *
 * <p>{@code id} is the workspace id inside its node (the {@code remote_id}
 * column); {@code nodeId} is selected only for nesting under the parent node.</p>
 */
@Table(name = "guild_workspace")
@Getter
@Setter
public class WorkspaceRow {

    @BomMapping("id")
    @Column(name = "id")
    private String id;

    @BomMapping("title")
    @Column(name = "title")
    private String title;

    @BomMapping("description")
    @Column(name = "description")
    private String description;

    @BomMapping("descriptionUpdatedAt")
    @Column(name = "description_updated_at")
    private Timestamp descriptionUpdatedAt;

    @Column(name = "node_id")
    private String nodeId;

    public WorkspaceRow() {
    }
}
