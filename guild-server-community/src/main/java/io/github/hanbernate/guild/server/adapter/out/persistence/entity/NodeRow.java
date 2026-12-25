package io.github.hanbernate.guild.server.adapter.out.persistence.entity;

import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;

/**
 * Flat row of a {@code guild_node} discovery or admin read.
 *
 * <p>{@code @BomMapping} names the read key; {@code @Column} names the projected
 * result label. Derived values ({@code available}, {@code reported}) are produced
 * as SELECT expressions by {@code NodeBomDao}.</p>
 */
@Table(name = "guild_node")
@Getter
@Setter
public class NodeRow {

    @BomMapping("id")
    @Column(name = "id")
    private String id;

    @BomMapping("name")
    @Column(name = "name")
    private String name;

    @BomMapping("description")
    @Column(name = "description")
    private String description;

    @BomMapping("enabled")
    @Column(name = "enabled")
    private Boolean enabled;

    @BomMapping("origin")
    @Column(name = "origin")
    private Boolean origin;

    @BomMapping("worker")
    @Column(name = "worker")
    private Boolean worker;

    @BomMapping("available")
    @Column(name = "available")
    private Boolean available;

    @BomMapping("reported")
    @Column(name = "reported")
    private Boolean reported;

    @Column(name = "public_key")
    private String publicKey;

    @BomMapping("publicKeyFingerprint")
    @Column(name = "public_key_fingerprint")
    private String publicKeyFingerprint;

    @BomMapping("profileUpdatedAt")
    @Column(name = "profile_updated_at")
    private Timestamp profileUpdatedAt;

    public NodeRow() {
    }
}
