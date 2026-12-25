package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.util.List;

/** Command to report one round from the receiving node. */
public record ReportCommissionCommand(
        String commissionId,
        int round,
        CommissionOutcome outcome,
        String summary,
        List<ArtifactRef> artifacts,
        List<FileRef> files,
        boolean truncated
) {

    public ReportCommissionCommand {
        summary = summary == null ? "" : summary;
        artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        files = files == null ? List.of() : List.copyOf(files);
        if (outcome != CommissionOutcome.COMPLETED && !artifacts.isEmpty()) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "artifacts are only supported on completed reports");
        }
        for (ArtifactRef artifact : artifacts) {
            if (artifact.file() >= files.size()) {
                throw new GuildException(GuildErrorCode.REQUEST,
                        "artifact file index " + artifact.file() + " is out of range for "
                                + files.size() + " files");
            }
        }
    }
}
