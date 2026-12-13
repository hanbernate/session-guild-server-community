package io.github.hanbernate.guild.api.model;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;

/**
 * Authenticated caller passed from the HTTP layer to the orchestrator.
 *
 * <p>The node id is the protocol identity: it is the {@code X-Guild-Node}
 * value that was verified against a registered public key. A server adapter
 * stores this object as a request attribute under {@link #ATTRIBUTE}.</p>
 */
public record GuildPrincipal(String nodeId, String nodeName, String authSource) {

    /** Request attribute name shared by both editions' controllers. */
    public static final String ATTRIBUTE = "io.github.hanbernate.guild.principal";

    public GuildPrincipal {
        nodeId = GuildIds.requireNodeId(nodeId);
        nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
        authSource = authSource == null || authSource.isBlank()
                ? GuildProtocol.AUTH_ED25519
                : authSource;
    }

    public GuildPrincipal(String nodeId, String nodeName) {
        this(nodeId, nodeName, GuildProtocol.AUTH_ED25519);
    }
}
