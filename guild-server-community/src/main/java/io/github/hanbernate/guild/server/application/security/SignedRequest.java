package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.ValidationUtils;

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
        method = ValidationUtils.requireNonBlank(method, "method");
        pathWithQuery = ValidationUtils.requireNonBlank(pathWithQuery, "pathWithQuery");
        nodeId = ValidationUtils.requireNodeId(nodeId);
        authToken = ValidationUtils.requireNonBlank(authToken, "authToken");
        body = body == null ? new byte[0] : body;
    }
}
