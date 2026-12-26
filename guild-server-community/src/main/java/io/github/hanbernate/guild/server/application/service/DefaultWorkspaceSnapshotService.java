package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure row-level diff between current workspace rows and an authoritative
 * snapshot.
 *
 * <p>Timestamps are compared at H2's stored precision (microseconds), so
 * re-reporting the same content plans nothing. Duplicate workspace ids in the
 * incoming snapshot are collapsed to one row. {@code WorkspaceSyncPlan.deleteIds}
 * carries the internal primary keys of stored rows, never the wire workspace id.</p>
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
            } else if (!sameContent(before, entry.getValue())) {
                updates.add(entry.getValue());
            }
        }

        List<Long> deleteIds = new ArrayList<>();
        for (Map.Entry<String, NodeWorkspace> entry : existing.entrySet()) {
            if (!desired.containsKey(entry.getKey())) {
                deleteIds.add(entry.getValue().id());
            }
        }
        return new WorkspaceSyncPlan(inserts, updates, deleteIds);
    }

    private static NodeWorkspace normalize(NodeWorkspace workspace) {
        Instant updated = workspace.descriptionUpdatedAt();
        return new NodeWorkspace(
                workspace.id(),
                workspace.workspaceId(),
                workspace.title(),
                workspace.description(),
                updated == null ? null : updated.truncatedTo(ChronoUnit.MICROS));
    }

    /** Compare content only; the internal primary key is not part of the snapshot. */
    private static boolean sameContent(NodeWorkspace left, NodeWorkspace right) {
        return left.workspaceId().equals(right.workspaceId())
                && left.title().equals(right.title())
                && left.description().equals(right.description())
                && java.util.Objects.equals(left.descriptionUpdatedAt(), right.descriptionUpdatedAt());
    }
}
