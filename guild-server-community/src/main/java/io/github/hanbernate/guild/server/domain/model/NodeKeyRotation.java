package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/** Validated public-key rotation for an existing node. */
public record NodeKeyRotation(String nodeId, String publicKey, String fingerprint) {

    public NodeKeyRotation {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        publicKey = ValidationUtils.requireNonBlank(publicKey, "publicKey");
        fingerprint = ValidationUtils.requireNonBlank(fingerprint, "fingerprint");
    }
}
