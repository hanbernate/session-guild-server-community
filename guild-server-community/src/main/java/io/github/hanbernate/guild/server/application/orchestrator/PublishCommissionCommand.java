package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.api.model.WorkspaceKey;

import java.util.List;

/**
 * Command to publish a commission. Built by the HTTP adapter from the wire request;
 * it contains no web DTO and no Guild Server-generated field.
 */
public record PublishCommissionCommand(
        WorkspaceKey workspace,
        String title,
        String commission,
        long commissionValue,
        String groupId,
        CommissionAcl access,
        String sandboxPermission,
        CommissionClient client,
        List<FileRef> files
) {

    public PublishCommissionCommand {
        if (workspace == null) {
            throw new IllegalArgumentException("workspace is required");
        }
        commission = GuildIds.requireNonBlank(commission, "commission");
        if (commissionValue < 0) {
            throw new IllegalArgumentException("commissionValue must be >= 0: " + commissionValue);
        }
        title = GuildIds.blankToNull(title);
        groupId = GuildIds.blankToNull(groupId);
        sandboxPermission = GuildIds.blankToNull(sandboxPermission);
        access = access == null ? CommissionAcl.default750() : access;
        files = files == null ? List.of() : List.copyOf(files);
    }
}
