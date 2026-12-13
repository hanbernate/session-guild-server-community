package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * One quest status. This record also represents a failed batch item: in that
 * case {@code ok=false}, {@code status="missing"} and {@code code}/{@code error}
 * are set. Keeping one concrete shape avoids a polymorphic JSON union that
 * every edition would have to deserialize with custom code.
 */
@Schema(description = "Quest status or one batch-status failure item")
public record QuestStatusResponse(
        @Schema(description = "False only for a batch-status missing item") boolean ok,
        @Schema(description = "Protocol version", example = "1") Integer protocol,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id") String sessionId,
        @Schema(description = "in_progress, completed, declined, or missing for a batch error",
                allowableValues = {"in_progress", "completed", "declined", "missing"})
        String status,
        @Schema(description = "Current round", example = "1") Integer round,
        @Schema(description = "Current round summary") String summary,
        @Schema(description = "Reported outcome", allowableValues = {"completed", "declined"}) String outcome,
        @Schema(description = "Artifact paths") List<Artifact> artifacts,
        @Schema(description = "Report file descriptors") List<FileDescriptor> files,
        @Schema(description = "Contractor session title") String title,
        @Schema(description = "Whether the contractor session is archived") Boolean archived,
        @Schema(description = "Whether the contractor turn is running") Boolean running,
        @Schema(description = "Whether the contractor session is active") Boolean active,
        @Schema(description = "Observation timestamp, Unix epoch milliseconds") Long checkedAt,
        @Schema(description = "Hub extension: summary was truncated at the storage limit") Boolean truncated,
        @Schema(description = "Hub relay metadata") RelayInfo relay,
        @Schema(description = "Error code for a batch failure item") String code,
        @Schema(description = "Error text for a batch failure item") String error
) {

    public QuestStatusResponse {
        protocol = protocol == null ? GuildProtocol.VERSION : protocol;
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.blankToNull(sessionId);
        status = GuildIds.requireNonBlank(status, "status");
        if (round != null && round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        if (outcome != null) {
            QuestOutcome.fromWire(outcome);
        }
        if (checkedAt != null && checkedAt < 0) {
            throw new IllegalArgumentException("checkedAt must not be negative");
        }
        artifacts = List.copyOf(artifacts == null ? List.of() : artifacts);
        files = List.copyOf(files == null ? List.of() : files);
    }

    /** Typed view for a real status; {@code null} for the literal {@code missing}. */
    public QuestStatus statusValue() {
        return QuestStatus.fromWireOrNull(status);
    }

    public QuestOutcome outcomeValue() {
        return QuestOutcome.fromWireOrNull(outcome);
    }

    public static QuestStatusResponse missing(String questId, String code, String error) {
        return new QuestStatusResponse(
                false,
                GuildProtocol.VERSION,
                questId,
                null,
                "missing",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                code,
                error
        );
    }
}
