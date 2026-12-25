package io.github.hanbernate.guild.server.config;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.auth.GuildSignatures;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import org.springframework.stereotype.Component;

import java.security.PublicKey;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory node directory used by the authentication filter.
 *
 * <p>The community edition reads the directory from configuration for this
 * slice; the production loader hot-reloads a file and mirrors it into the
 * database. Authentication intentionally reads memory: the Guild Server never calls a
 * node back, and a per-request database hit buys nothing.</p>
 */
@Component
public class NodeDirectory {

    private final Map<String, NodeIdentity> byId;

    public NodeDirectory(GuildProperties properties) {
        Map<String, NodeIdentity> nodes = new LinkedHashMap<>();
        Map<String, String> fingerprintOwners = new LinkedHashMap<>();
        for (GuildProperties.NodeConfig config : properties.getNodes()) {
            if (config == null) {
                continue;
            }
            String id = ValidationUtils.requireNodeId(config.getId());
            String name = config.getName() == null || config.getName().isBlank()
                    ? id : config.getName();
            PublicKey publicKey;
            try {
                publicKey = GuildSignatures.parsePublicKey(config.getPublicKey());
            } catch (GuildException failure) {
                throw new GuildException(GuildErrorCode.SERVER,
                        "node " + id + " has an unreadable public key", failure);
            }
            String fingerprint = GuildSignatures.fingerprint(publicKey);
            String existing = fingerprintOwners.putIfAbsent(fingerprint, id);
            if (existing != null) {
                throw new GuildException(GuildErrorCode.SERVER,
                        "nodes " + existing + " and " + id + " share a public key fingerprint");
            }
            NodeIdentity identity = new NodeIdentity(
                    id,
                    name,
                    config.getDescription(),
                    publicKey,
                    fingerprint,
                    GuildSignatures.authSource(publicKey),
                    config.isOrigin(),
                    config.isWorker(),
                    config.isEnabled()
            );
            if (nodes.putIfAbsent(id, identity) != null) {
                throw new GuildException(GuildErrorCode.SERVER,
                        "duplicate node id in configuration: " + id);
            }
        }
        this.byId = Collections.unmodifiableMap(nodes);
    }

    public Optional<NodeIdentity> find(String nodeId) {
        return Optional.ofNullable(byId.get(nodeId));
    }

    public Map<String, NodeIdentity> all() {
        return byId;
    }

    public record NodeIdentity(
            String id,
            String name,
            String description,
            PublicKey publicKey,
            String fingerprint,
            String authSource,
            boolean origin,
            boolean worker,
            boolean enabled
    ) {
    }
}
