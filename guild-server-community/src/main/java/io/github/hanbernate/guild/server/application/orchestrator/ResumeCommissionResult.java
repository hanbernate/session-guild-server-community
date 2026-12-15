package io.github.hanbernate.guild.server.application.orchestrator;

/** Result of a resume command; both flags are delivery facts the Guild Server knows. */
public record ResumeCommissionResult(boolean restored, boolean delivered) {
}
