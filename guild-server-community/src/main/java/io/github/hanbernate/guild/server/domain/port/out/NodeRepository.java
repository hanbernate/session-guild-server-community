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
 * <p>Repository ports are reactive boundaries: every parameter and every
 * result is a {@code Mono}, for reads and writes alike. Implementations wrap
 * the blocking JDBC work inside the returned {@code Mono} without hopping
 * schedulers, so the work runs on the subscribing thread.</p>
 *
 * <p>Writes are idempotent overwrite-style updates and no transaction spans
 * them: each write converges to its target state on its own, and a failed
 * write is recovered by retrying with the same input.</p>
 */
public interface NodeRepository {

    Mono<List<NodeProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    );

    Mono<List<NodeRecord>> findAll();

    Mono<NodeRecord> insert(Mono<NewNode> node, Mono<Instant> now);

    Mono<NodeRecord> updateProfile(
            Mono<String> nodeId,
            Mono<String> name,
            Mono<String> description,
            Mono<Instant> now
    );

    Mono<NodeRecord> replacePublicKey(Mono<NodeKeyRotation> rotation, Mono<Instant> now);

    Mono<NodeRecord> updateFlags(Mono<NodeFlagsUpdate> update, Mono<Instant> now);
}
