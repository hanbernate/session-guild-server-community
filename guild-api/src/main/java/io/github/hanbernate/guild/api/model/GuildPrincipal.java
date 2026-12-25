package io.github.hanbernate.guild.api.model;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.GuildProtocol;

/**
 * Authenticated caller passed from the HTTP layer to the orchestrator.
 *
 * <p>The node id is the protocol identity: it is the {@code X-Guild-Node}
 * value that was verified against a registered public key. A server adapter
 * stores this object as a request attribute under {@link #ATTRIBUTE}.</p>
 *
 * <p>{@code authNonce} is the one-time nonce from {@code X-Guild-Auth}. The
 * server no longer stores nonces, but a content-less command (resume) uses the
 * nonce as its command id: replaying the same signed request must not append a
 * second event, while a newly signed request must. It is transport metadata,
 * not an authorization input.</p>
 */
public record GuildPrincipal(
        String nodeId,
        String nodeName,
        String authSource,
        String authNonce
) {

    /** Request attribute name shared by both editions' controllers. */
    public static final String ATTRIBUTE = "io.github.hanbernate.guild.principal";

    public GuildPrincipal {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
        authSource = authSource == null || authSource.isBlank()
                ? GuildProtocol.AUTH_ED25519
                : authSource;
        authNonce = ValidationUtils.blankToNull(authNonce);
    }

    public GuildPrincipal(String nodeId, String nodeName, String authSource) {
        this(nodeId, nodeName, authSource, null);
    }

    public GuildPrincipal(String nodeId, String nodeName) {
        this(nodeId, nodeName, GuildProtocol.AUTH_ED25519, null);
    }
}
