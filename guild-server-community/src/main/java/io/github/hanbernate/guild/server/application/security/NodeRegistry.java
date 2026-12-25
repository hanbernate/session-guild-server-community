package io.github.hanbernate.guild.server.application.security;

import java.util.List;
import java.util.Optional;

/** Immutable-snapshot lookup used by signature verification. */
public interface NodeRegistry {

    Optional<NodeIdentity> find(String nodeId);

    Optional<NodeIdentity> findByFingerprint(String fingerprint);

    List<NodeIdentity> all();

    void reload();
}
