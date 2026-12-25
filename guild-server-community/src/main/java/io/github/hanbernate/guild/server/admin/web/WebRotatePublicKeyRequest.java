package io.github.hanbernate.guild.server.admin.web;

import jakarta.validation.constraints.NotBlank;

/** Rotate an existing node's trusted public key. */
public record WebRotatePublicKeyRequest(@NotBlank String publicKey) {
}
