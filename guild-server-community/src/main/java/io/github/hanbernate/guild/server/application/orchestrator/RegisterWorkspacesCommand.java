package io.github.hanbernate.guild.server.application.orchestrator;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Command to replace the workspaces one node exposes. */
public record RegisterWorkspacesCommand(List<WorkspaceRegistration> workspaces) {

    public static final int MAX_WORKSPACES = 500;

    public RegisterWorkspacesCommand {
        List<WorkspaceRegistration> entries = workspaces == null ? List.of() : List.copyOf(workspaces);
        if (entries.size() > MAX_WORKSPACES) {
            throw new IllegalArgumentException(
                    "at most " + MAX_WORKSPACES + " workspaces may be registered: " + entries.size());
        }
        Set<String> seen = new HashSet<>();
        for (WorkspaceRegistration entry : entries) {
            if (!seen.add(entry.remoteId())) {
                throw new IllegalArgumentException("duplicate workspace id: " + entry.remoteId());
            }
        }
        workspaces = entries;
    }
}
