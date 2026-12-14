package io.github.hanbernate.guild.server.application.orchestrator;

/** Result of a resume command; both flags are delivery facts the hub knows. */
public record ResumeQuestResult(boolean restored, boolean delivered) {
}
