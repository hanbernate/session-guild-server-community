package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.application.security.NodeIdentity;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.application.service.DefaultNodeRegistryService;
import io.github.hanbernate.guild.server.application.service.NodeRegistryService;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Database-only auth registry backed by {@code guild_node}.
 *
 * <p>There is no static configuration fallback. Writes in the node/admin
 * orchestrators call {@link #reload()} after commit; a cache miss on lookup also
 * reloads once so rows inserted directly into the database (for example by a
 * test fixture) become visible without a restart.</p>
 */
@Component
public final class DbNodeRegistry implements NodeRegistry {

    private final NodeRepository nodeRepository;
    private final NodeRegistryService registryService;
    private volatile Map<String, NodeIdentity> snapshot = Map.of();

    public DbNodeRegistry(NamedParameterJdbcTemplate jdbc) {
        this.nodeRepository = new JdbcNodeRepository(jdbc);
        this.registryService = new DefaultNodeRegistryService();
        try {
            loadSnapshot();
        } catch (DataAccessException failure) {
            // The SQL initializer may not have run yet while beans are wired;
            // ApplicationReadyEvent reloads once the schema is ready.
            snapshot = Map.of();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        reload();
    }

    @Override
    public Optional<NodeIdentity> find(String nodeId) {
        NodeIdentity identity = snapshot.get(nodeId);
        if (identity == null) {
            reload();
            identity = snapshot.get(nodeId);
        }
        return Optional.ofNullable(identity);
    }

    @Override
    public Optional<NodeIdentity> findByFingerprint(String fingerprint) {
        if (fingerprint == null) {
            return Optional.empty();
        }
        Optional<NodeIdentity> found = findByFingerprintIn(snapshot, fingerprint);
        if (found.isEmpty()) {
            reload();
            return findByFingerprintIn(snapshot, fingerprint);
        }
        return found;
    }

    @Override
    public List<NodeIdentity> all() {
        if (snapshot.isEmpty()) {
            reload();
        }
        return List.copyOf(snapshot.values());
    }

    @Override
    public void reload() {
        loadSnapshot();
    }

    private void loadSnapshot() {
        Map<String, NodeIdentity> loaded = new LinkedHashMap<>();
        for (NodeRecord record : nodeRepository.findAll()) {
            NodeIdentity identity = registryService.toIdentity(record);
            loaded.put(identity.id(), identity);
        }
        snapshot = Map.copyOf(loaded);
    }

    private static Optional<NodeIdentity> findByFingerprintIn(
            Map<String, NodeIdentity> identities, String fingerprint) {
        return identities.values().stream()
                .filter(identity -> fingerprint.equals(identity.fingerprint()))
                .findFirst();
    }
}
