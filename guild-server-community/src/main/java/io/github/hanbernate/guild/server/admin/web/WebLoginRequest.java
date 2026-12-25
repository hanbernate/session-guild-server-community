package io.github.hanbernate.guild.server.admin.web;

import jakarta.validation.constraints.NotBlank;

/** Login payload; the single configured admin password is the credential. */
public record WebLoginRequest(@NotBlank String password) {
}
