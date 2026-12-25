package io.github.hanbernate.guild.server.application.orchestrator;

/** Command to wake or restore the agent session. */
public record ResumeCommissionCommand(String commissionId) {
}
