package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/** Validated public key to insert for a new node. */
public record NewNode(String id, String publicKey, String fingerprint) {

    public NewNode {
        id = ValidationUtils.requireNodeId(id);
        publicKey = ValidationUtils.requireNonBlank(publicKey, "publicKey");
        fingerprint = ValidationUtils.requireNonBlank(fingerprint, "fingerprint");
    }
}
