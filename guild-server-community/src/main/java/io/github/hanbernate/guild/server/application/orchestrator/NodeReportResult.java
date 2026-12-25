package io.github.hanbernate.guild.server.application.orchestrator;

import java.time.Instant;

/** Result of accepting a node profile snapshot. */
public record NodeReportResult(String nodeId, int workspaceCount, Instant updatedAt) {
}
