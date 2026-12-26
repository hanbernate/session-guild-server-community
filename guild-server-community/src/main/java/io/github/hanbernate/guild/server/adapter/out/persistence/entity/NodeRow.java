package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;

/**
 * Physical columns of a {@code guild_node} row.
 *
 * <p>{@code @BomMapping} names the read key; {@code @Column} is the physical
 * column name, so the SELECT list and {@code CamelRowMapper} share one source
 * of truth. Computed fields ({@code available}, {@code reported}) and group
 * memberships are derived outside SQL.</p>
 */
@Table(name = "guild_node")
@Getter
@Setter
public class NodeRow {

    @BomMapping("id")
    @Column(name = "node_id")
    private String id;

    @BomMapping("name")
    @Column(name = "display_name")
    private String name;

    @BomMapping("description")
    @Column(name = "description")
    private String description;

    @BomMapping("enabled")
    @Column(name = "enabled")
    private Boolean enabled;

    @BomMapping("origin")
    @Column(name = "role_origin")
    private Boolean origin;

    @BomMapping("worker")
    @Column(name = "role_worker")
    private Boolean worker;

    @Column(name = "link_state")
    private String linkState;

    @BomMapping("publicKeyFingerprint")
    @Column(name = "key_fingerprint")
    private String publicKeyFingerprint;

    @BomMapping("profileUpdatedAt")
    @Column(name = "profile_updated_at")
    private Timestamp profileUpdatedAt;

    @Column(name = "public_key")
    private String publicKey;

    public NodeRow() {
    }
}
