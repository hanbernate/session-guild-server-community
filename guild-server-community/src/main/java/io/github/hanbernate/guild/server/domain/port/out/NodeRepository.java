package io.github.hanbernate.guild.server.domain.port.out;

import io.github.hanbernate.guild.server.domain.model.NewNode;
import io.github.hanbernate.guild.server.domain.model.NodeFlagsUpdate;
import io.github.hanbernate.guild.server.domain.model.NodeKeyRotation;
import io.github.hanbernate.guild.server.domain.model.NodeProjection;
import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.jsonbom.api.Bom;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * Read/write port for {@code guild_node} only.
 *
 * <p>The discovery read returns Mono so the orchestrator can start it in
 * parallel with the workspace read. The writes are blocking because the
 * orchestrator must hold the node and workspace writes in one JDBC transaction;
 * a Reactor transaction manager is not available for this H2/JDBC stack.</p>
 */
public interface NodeRepository {

    Mono<List<NodeProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    );

    List<NodeRecord> findAll();

    NodeRecord insert(NewNode node, Instant now);

    NodeRecord updateProfile(String nodeId, String name, String description, Instant now);

    NodeRecord replacePublicKey(NodeKeyRotation rotation, Instant now);

    NodeRecord updateFlags(NodeFlagsUpdate update, Instant now);
}
