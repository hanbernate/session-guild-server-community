package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.server.domain.model.QuestClient;
import io.github.hanbernate.guild.api.model.WorkspaceKey;

import java.util.List;

/**
 * Command to publish a quest. Built by the HTTP adapter from the wire request;
 * it contains no web DTO and no hub-generated field.
 */
public record PublishQuestCommand(
        WorkspaceKey workspace,
        String title,
        String quest,
        long questValue,
        String groupId,
        QuestAcl access,
        String sandboxPermission,
        QuestClient client,
        List<FileRef> files
) {

    public PublishQuestCommand {
        if (workspace == null) {
            throw new IllegalArgumentException("workspace is required");
        }
        quest = GuildIds.requireNonBlank(quest, "quest");
        if (questValue < 0) {
            throw new IllegalArgumentException("questValue must be >= 0: " + questValue);
        }
        title = GuildIds.blankToNull(title);
        groupId = GuildIds.blankToNull(groupId);
        sandboxPermission = GuildIds.blankToNull(sandboxPermission);
        access = access == null ? QuestAcl.default750() : access;
        files = files == null ? List.of() : List.copyOf(files);
    }
}
