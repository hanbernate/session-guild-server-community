package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.server.domain.model.Routing;

import java.util.List;

/**
 * Command to publish a commission. Built by the HTTP adapter from the wire request;
 * it contains no web DTO and no Guild Server-generated field.
 */
public record PublishCommissionCommand(
        String nodeId,
        String workspaceId,
        String title,
        String commission,
        long commissionValue,
        String groupId,
        CommissionAcl access,
        String sandboxPermission,
        CommissionClient client,
        Routing routing,
        List<FileRef> files
) {

    public PublishCommissionCommand {
        nodeId = ValidationUtils.requireNodeId(nodeId);
        workspaceId = ValidationUtils.requireWorkspaceId(workspaceId);
        title = ValidationUtils.blankToNull(title);
        groupId = ValidationUtils.blankToNull(groupId);
        sandboxPermission = ValidationUtils.blankToNull(sandboxPermission);
        access = access == null ? CommissionAcl.default750() : access;
        if (routing == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "routing is required");
        }
        files = files == null ? List.of() : List.copyOf(files);
    }
}
