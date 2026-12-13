package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Response of {@code POST /quests}.
 */
@Schema(description = "Quest accepted by the target node")
public record PublishQuestResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Quest id") String questId,
        @Schema(description = "Contractor session id on the target node") String sessionId,
        @Schema(description = "Contractor session title") String title,
        @Schema(description = "Target workspace") WorkspaceRef workspace,
        @Schema(description = "Preset actually granted by the target") String permission,
        @Schema(description = "Effective reporting discipline", allowableValues = {"review", "unattended"})
        String mode,
        @Schema(description = "Files staged into the contractor session") List<FileDescriptor> files,
        @Schema(description = "Whether this is an idempotent replay") Boolean duplicate,
        @Schema(description = "Human-readable notes") List<String> notes,
        @Schema(description = "Hub relay metadata") RelayInfo relay
) {

    public PublishQuestResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
        title = GuildIds.blankToNull(title);
        if (workspace == null) {
            throw new IllegalArgumentException("workspace must not be null");
        }
        permission = GuildIds.blankToNull(permission);
        mode = QuestMode.normalizeOrDefault(mode);
        files = List.copyOf(files == null ? List.of() : files);
        notes = List.copyOf(notes == null ? List.of() : notes);
    }
}
