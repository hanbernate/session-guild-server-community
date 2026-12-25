package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.FileRef;

import java.util.List;

/** Command to append a follow-up or open the next round. */
public record AppendCommissionCommand(
        String commissionId,
        String message,
        int round,
        List<FileRef> files
) {

    public AppendCommissionCommand {
        files = files == null ? List.of() : List.copyOf(files);
    }
}
