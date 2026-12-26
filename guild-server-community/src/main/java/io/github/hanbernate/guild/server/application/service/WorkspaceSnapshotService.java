package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;

import java.util.List;

/**
 * Pure workspace-snapshot diffing shared by the plugin report path and the
 * admin mutations. Implementations compare one authoritative snapshot against
 * the current rows and return the row-level plan the repository applies; no
 * IO, no Mono.
 *
 * <p>Values are compared at the precision the store keeps (report timestamps
 * are truncated to the stored timestamp precision) so re-reporting identical
 * content plans nothing.</p>
 */
public interface WorkspaceSnapshotService {

    WorkspaceSyncPlan plan(List<NodeWorkspace> current, List<NodeWorkspace> snapshot);
}
