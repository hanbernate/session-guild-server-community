package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Request of {@code POST /quests}.
 */
@Schema(description = "Publish one quest to a workspace on a worker node")
public record PublishQuestRequest(
        @Schema(description = "Protocol version", defaultValue = "1", example = "1") Integer protocol,
        @Schema(description = "Idempotency key, unique per origin node", example = "q-1a2b3c4d")
        String questId,
        @Schema(description = "Workspace routing key or unique title", example = "winbox/6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
        String workspace,
        @Schema(description = "Display title", example = "Re-render the third shot") String title,
        @Schema(description = "Requirement text", maxLength = 1048576)
        String quest,
        @Schema(description = "Reporting discipline", allowableValues = {"review", "unattended"}, defaultValue = "review")
        String mode,
        @Schema(description = "Requested preset hint; the target node decides the grant") String permission,
        @Schema(description = "Optional model selection for the contractor session") ModelSelection selection,
        @Schema(description = "Initiating client session") ClientRef client,
        @Schema(description = "Initiating peer") Initiator initiator,
        @Schema(description = "Files already uploaded to the target peer") List<FileDescriptor> files
) {

    public PublishQuestRequest {
        protocol = protocol == null ? GuildProtocol.VERSION : protocol;
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        questId = GuildIds.requireQuestId(questId);
        workspace = GuildIds.requireNonBlank(workspace, "workspace");
        title = GuildIds.blankToNull(title);
        quest = GuildIds.requireNonBlank(quest, "quest");
        mode = QuestMode.normalizeOrDefault(mode);
        permission = GuildIds.blankToNull(permission);
        files = List.copyOf(files == null ? List.of() : files);
    }

    public QuestMode modeValue() {
        return QuestMode.fromWire(mode);
    }
}
