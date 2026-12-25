package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.security.PublicKey;
import java.time.Instant;
import java.util.List;

/** Authenticated node identity used by the request verifier and the registry cache. */
public record NodeIdentity(
        String id,
        String name,
        String description,
        PublicKey publicKey,
        String fingerprint,
        String authSource,
        boolean origin,
        boolean worker,
        boolean enabled,
        List<String> groups,
        Instant profileUpdatedAt
) {

    public NodeIdentity {
        id = ValidationUtils.requireNodeId(id);
        name = name == null || name.isBlank() ? id : name;
        description = description == null ? "" : description;
        if (publicKey == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "publicKey is required");
        }
        fingerprint = ValidationUtils.requireNonBlank(fingerprint, "fingerprint");
        authSource = ValidationUtils.requireNonBlank(authSource, "authSource");
        groups = groups == null ? List.of() : List.copyOf(groups);
    }
}
