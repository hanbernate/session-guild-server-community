package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** Command to wake or restore the agent session. */
public record ResumeCommissionCommand(String commissionId) {

    public ResumeCommissionCommand {
        commissionId = GuildIds.requireCommissionId(commissionId);
    }
}
