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
 * the blocking JDBC work inside the returned {@code Mono}; the orchestrator
 * only composes signals and keeps the node and workspace writes inside one
 * JDBC transaction by subscribing the write {@code Mono}s within the
 * transaction boundary.</p>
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
     * issuing SQL. The result is reactive so the repository can inspect the
     * selection without blocking the caller.</p>
     */
    Mono<Map<String, List<NodeWorkspace>>> findByNodeIds(
            Mono<Collection<String>> nodeIds,
            Mono<Bom> selection
    );

    Mono<Void> replaceSnapshot(
            Mono<String> nodeId,
            Mono<List<NodeWorkspace>> workspaces,
            Mono<Instant> now
    );
}
