package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.RoutingSource;

/** Why a remote target workspace was selected and how the selection was made. */
public record Routing(String reason, RoutingSource source) {

    public Routing {
        reason = ValidationUtils.requireNonBlank(reason, "routing reason");
        if (source == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "routing source is required");
        }
    }
}
