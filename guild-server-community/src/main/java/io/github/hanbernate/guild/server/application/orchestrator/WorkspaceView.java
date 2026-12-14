package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.WorkspaceKey;

/** One workspace in a discovery result, before the wire routing key is built. */
public record WorkspaceView(WorkspaceKey key, String title) {

    public WorkspaceView {
        if (key == null) {
            throw new IllegalArgumentException("workspace key is required");
        }
        title = title == null ? "" : title;
    }
}
