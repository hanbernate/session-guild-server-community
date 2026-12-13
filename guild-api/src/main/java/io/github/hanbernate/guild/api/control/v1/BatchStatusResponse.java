package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Response of {@code POST /quests/status}. Each element is either a normal
 * status or a {@link QuestStatusResponse#missing(String, String, String)} item.
 */
@Schema(description = "Per-quest reconciliation result")
public record BatchStatusResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "One result per requested quest") List<QuestStatusResponse> quests
) {

    public BatchStatusResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        quests = List.copyOf(quests == null ? List.of() : quests);
    }
}
