package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure row-level diff between current workspace rows and an authoritative
 * snapshot.
 *
 * <p>Timestamps are compared at H2's stored precision (microseconds), so
 * re-reporting the same content plans nothing. Duplicate workspace ids in the
 * incoming snapshot are collapsed to one row.</p>
 */
@Service
public class DefaultWorkspaceSnapshotService implements WorkspaceSnapshotService {

    @Override
    public WorkspaceSyncPlan plan(List<NodeWorkspace> current, List<NodeWorkspace> snapshot) {
        Map<String, NodeWorkspace> existing = new LinkedHashMap<>();
        if (current != null) {
            for (NodeWorkspace row : current) {
                existing.putIfAbsent(row.workspaceId(), normalize(row));
            }
        }
        Map<String, NodeWorkspace> desired = new LinkedHashMap<>();
        if (snapshot != null) {
            for (NodeWorkspace row : snapshot) {
                desired.putIfAbsent(row.workspaceId(), normalize(row));
            }
        }

        List<NodeWorkspace> inserts = new ArrayList<>();
        List<NodeWorkspace> updates = new ArrayList<>();
        for (Map.Entry<String, NodeWorkspace> entry : desired.entrySet()) {
            NodeWorkspace before = existing.get(entry.getKey());
            if (before == null) {
                inserts.add(entry.getValue());
            } else if (!before.equals(entry.getValue())) {
                updates.add(entry.getValue());
            }
        }

        Set<String> deleteIds = new LinkedHashSet<>(existing.keySet());
        deleteIds.removeAll(desired.keySet());
        return new WorkspaceSyncPlan(inserts, updates, new ArrayList<>(deleteIds));
    }

    private static NodeWorkspace normalize(NodeWorkspace workspace) {
        Instant updated = workspace.descriptionUpdatedAt();
        return new NodeWorkspace(
                workspace.workspaceId(),
                workspace.title(),
                workspace.description(),
                updated == null ? null : updated.truncatedTo(ChronoUnit.MICROS));
    }
}
