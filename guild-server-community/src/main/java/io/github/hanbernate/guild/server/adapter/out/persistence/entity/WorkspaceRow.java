package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;

/**
 * Physical columns of a {@code guild_workspace} row.
 *
 * <p>{@code internalId} is the auto-increment primary key used for deletes;
 * {@code remoteId} is the workspace id inside its node (the {@code remote_id}
 * natural key) and is the only workspace id exposed on the wire. {@code nodeId}
 * is selected only for nesting under the parent node.</p>
 */
@Table(name = "guild_workspace")
@Getter
@Setter
public class WorkspaceRow {

    @Column(name = "id")
    private Long internalId;

    @BomMapping("id")
    @Column(name = "remote_id")
    private String remoteId;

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
