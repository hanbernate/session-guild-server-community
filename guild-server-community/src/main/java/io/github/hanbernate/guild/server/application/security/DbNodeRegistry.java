package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.auth.GuildSignatures;
import io.github.hanbernate.guild.server.application.service.NodeRegistryService;
import io.github.hanbernate.guild.server.config.NodeDirectory;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable-snapshot auth registry backed by {@code guild_node}.
 *
 * <p>Configured static nodes are kept as a fallback so an existing configuration
 * keeps working; database rows take precedence for the same node id. Writes in
 * the node/admin registry orchestrators call {@link #reload()} after commit so
 * signature verification sees the new key, flags or registration immediately.</p>
 */
@Component
public final class DbNodeRegistry implements NodeRegistry {

    private final NodeRepository nodeRepository;
    private final NodeRegistryService registryService;
    private final NodeDirectory directory;
    private volatile Map<String, NodeIdentity> snapshot = Map.of();

    public DbNodeRegistry(
            NodeRepository nodeRepository,
            NodeRegistryService registryService,
            NodeDirectory directory
    ) {
        this.nodeRepository = nodeRepository;
        this.registryService = registryService;
        this.directory = directory;
        try {
            loadSnapshot();
        } catch (DataAccessException failure) {
            // The SQL initializer may not have run yet while beans are wired;
            // ApplicationReadyEvent reloads once the schema is ready.
            snapshot = Map.copyOf(configIdentities());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        reload();
    }

    @Override
    public Optional<NodeIdentity> find(String nodeId) {
        return Optional.ofNullable(snapshot.get(nodeId));
    }

    @Override
    public Optional<NodeIdentity> findByFingerprint(String fingerprint) {
        if (fingerprint == null) {
            return Optional.empty();
        }
        return snapshot.values().stream()
                .filter(identity -> fingerprint.equals(identity.fingerprint()))
                .findFirst();
    }

    @Override
    public List<NodeIdentity> all() {
        return List.copyOf(snapshot.values());
    }

    @Override
    public void reload() {
        loadSnapshot();
    }

    private void loadSnapshot() {
        Map<String, NodeIdentity> merged = new LinkedHashMap<>();
        merged.putAll(configIdentities());
        // Workspace snapshots are validated on write; auth identity needs only node rows.
        for (NodeRecord record : nodeRepository.findAll()) {
            NodeIdentity identity = registryService.toIdentity(record);
            merged.put(identity.id(), identity);
        }
        snapshot = Map.copyOf(merged);
    }

    private Map<String, NodeIdentity> configIdentities() {
        Map<String, NodeIdentity> identities = new LinkedHashMap<>();
        directory.all().forEach((id, config) -> identities.put(id, new NodeIdentity(
                config.id(),
                config.name(),
                config.description(),
                config.publicKey(),
                config.fingerprint(),
                GuildSignatures.authSource(config.publicKey()),
                config.origin(),
                config.worker(),
                config.enabled(),
                List.of(),
                null)));
        return identities;
    }
}
