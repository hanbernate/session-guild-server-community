package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** Command to wake or restore the contractor session. */
public record ResumeQuestCommand(String questId) {

    public ResumeQuestCommand {
        questId = GuildIds.requireQuestId(questId);
    }
}
