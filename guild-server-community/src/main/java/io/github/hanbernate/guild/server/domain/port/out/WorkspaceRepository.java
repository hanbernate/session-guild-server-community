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
 * Read/write port for {@code guild_workspace} only. The discovery read is
 * reactive so the orchestrator can start it in parallel with the node read;
 * snapshot replacement is blocking and participates in the orchestrator's
 * JDBC transaction.
 */
public interface WorkspaceRepository {

    Mono<List<WorkspaceProjection>> findAvailable(
            Mono<NodeQueryFilter> filter,
            Mono<Bom> selection
    );

    Map<String, List<NodeWorkspace>> findByNodeIds(Collection<String> nodeIds);

    void replaceSnapshot(String nodeId, List<NodeWorkspace> workspaces, Instant now);
}
