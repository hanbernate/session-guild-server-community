package io.github.hanbernate.guild.server.domain.port.out;

import io.github.hanbernate.guild.server.domain.model.NodeQueryFilter;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import io.github.hanbernate.guild.server.domain.model.WorkspaceProjection;
import io.github.hanbernate.jsonbom.api.Bom;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Read/write port for {@code guild_workspace} only.
 *
 * <p>Repository ports are reactive boundaries: every parameter and every
 * result is a {@code Mono}, for reads and writes alike. Implementations wrap
 * the blocking JDBC work inside the returned {@code Mono} without hopping
 * schedulers, so the work runs on the subscribing thread.</p>
 *
 * <p>Writes are idempotent and no transaction spans them: each write converges
 * to its target state on its own, and a partially applied write is recovered
 * by retrying with the same input.</p>
 */
public interface WorkspaceRepository {

    Mono<List<WorkspaceProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    );

    /**
     * Read the selected workspace columns for the given nodes.
     *
     * <p>The selection is BOM-aware: when the caller did not select a
     * {@code nodes.workspaces} subtree this returns an empty map without
     * issuing SQL.</p>
     */
    Mono<Map<String, List<NodeWorkspace>>> findByNodeIds(
            Mono<Collection<String>> nodeIds,
            Mono<Bom> selection
    );

    /**
     * Apply one authoritative workspace snapshot as a row-level diff: insert
     * rows the snapshot adds, update rows whose content changed and delete
     * rows missing from the snapshot. Unchanged rows stay untouched and keep
     * their {@code reported_at}; inserted and updated rows are stamped with
     * {@code now}.
     *
     * <p>The snapshot semantics stay full replacement at the logical level (a
     * workspace missing from the snapshot disappears). The write is
     * idempotent: retrying with the same snapshot after a partial failure
     * converges, so no transaction is taken here.</p>
     */
    Mono<Void> applySnapshot(
            Mono<String> nodeId,
            Mono<List<NodeWorkspace>> snapshot,
            Mono<Instant> now
    );
}
