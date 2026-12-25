package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.ValidationUtils;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Register a new trusted node using only its id and public key. */
public record WebRegisterNodeRequest(
        @NotBlank
        @Pattern(regexp = ValidationUtils.NODE_ID_PATTERN, message = "nodeId has invalid syntax")
        String nodeId,
        @NotBlank String publicKey
) {
}
