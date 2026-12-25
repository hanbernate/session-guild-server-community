package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;

/** Filters and field selection for workspace discovery. */
public record AvailableNodesQuery(String nodeId, String groupId, Bom bom) {

    public AvailableNodesQuery {
        nodeId = ValidationUtils.blankToNull(nodeId);
        groupId = ValidationUtils.blankToNull(groupId);
        if (bom == null || bom.isEmpty()) {
            throw new GuildException(GuildErrorCode.REQUEST, "bom is required");
        }
        BomOrValue nodes = bom.get("nodes");
        if (nodes == null || nodes.bom() == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "bom.nodes must be an object");
        }
    }
}
