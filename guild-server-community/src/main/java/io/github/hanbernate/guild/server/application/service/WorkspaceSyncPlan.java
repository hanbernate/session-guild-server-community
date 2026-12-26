package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;

import java.util.List;

/**
 * Pure diff between the workspace rows that currently exist for one node and
 * one authoritative report snapshot.
 *
 * <p>Rows whose content is unchanged are left out of the plan so the store can
 * preserve them untouched.</p>
 *
 * @param inserts rows the snapshot adds (or whose id is new)
 * @param updates existing rows whose content changed
 * @param deleteIds ids present in the store but missing from the snapshot
 */
public record WorkspaceSyncPlan(
        List<NodeWorkspace> inserts,
        List<NodeWorkspace> updates,
        List<String> deleteIds
) {

    public WorkspaceSyncPlan {
        inserts = inserts == null ? List.of() : List.copyOf(inserts);
        updates = updates == null ? List.of() : List.copyOf(updates);
        deleteIds = deleteIds == null ? List.of() : List.copyOf(deleteIds);
    }
}
