package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.GuildIds;

/**
 * One signed request as the filter saw it.
 *
 * @param method        HTTP method, upper-cased canonical input
 * @param pathWithQuery raw path plus raw query, never URL-decoded
 * @param body          raw body bytes; empty for GET and for streaming uploads
 * @param nodeId        {@code X-Guild-Node}
 * @param authToken     {@code X-Guild-Auth}
 */
public record SignedRequest(
        String method,
        String pathWithQuery,
        byte[] body,
        String nodeId,
        String authToken
) {

    public SignedRequest {
        method = GuildIds.requireNonBlank(method, "method");
        pathWithQuery = GuildIds.requireNonBlank(pathWithQuery, "pathWithQuery");
        nodeId = GuildIds.requireNodeId(nodeId);
        authToken = GuildIds.requireNonBlank(authToken, "authToken");
        body = body == null ? new byte[0] : body;
    }
}
