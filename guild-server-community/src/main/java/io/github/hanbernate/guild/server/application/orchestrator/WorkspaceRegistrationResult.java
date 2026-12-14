package io.github.hanbernate.guild.server.application.orchestrator;

/** Result of replacing a node's workspace snapshot. */
public record WorkspaceRegistrationResult(int count) {

    public WorkspaceRegistrationResult {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
    }
}
