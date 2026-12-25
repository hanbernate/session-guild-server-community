package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

import java.time.Instant;
import java.util.List;

/** Complete node registry row, including the fields needed by the admin list. */
public record NodeRecord(
        String id,
        String name,
        String description,
        String publicKey,
        String fingerprint,
        boolean enabled,
        boolean origin,
        boolean worker,
        List<String> groups,
        Instant profileUpdatedAt
) {

    public NodeRecord {
        id = ValidationUtils.requireNodeId(id);
        name = name == null || name.isBlank() ? id : name;
        description = description == null ? "" : description;
        publicKey = ValidationUtils.requireNonBlank(publicKey, "publicKey");
        fingerprint = ValidationUtils.requireNonBlank(fingerprint, "fingerprint");
        groups = groups == null ? List.of() : List.copyOf(groups);
    }
}
