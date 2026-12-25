package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/**
 * Optional exact filters for available-node discovery.
 *
 * <p>{@code nodeId} is a node-table read filter; {@code groupId} is resolved
 * after the independent node/group reads, so both table-scoped repositories
 * ignore the group field.</p>
 */
public record NodeQueryFilter(String nodeId, String groupId) {

    public NodeQueryFilter {
        nodeId = ValidationUtils.blankToNull(nodeId);
        groupId = ValidationUtils.blankToNull(groupId);
    }
}
