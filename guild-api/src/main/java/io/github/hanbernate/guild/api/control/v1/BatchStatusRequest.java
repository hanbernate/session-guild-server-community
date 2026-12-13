package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Request of {@code POST /quests/status}.
 */
@Schema(description = "Batch quest reconciliation request")
public record BatchStatusRequest(
        @Schema(description = "Quests to query; at most 200 entries") List<StatusQuery> quests
) {

    public BatchStatusRequest {
        quests = List.copyOf(quests == null ? List.of() : quests);
        if (quests.size() > GuildProtocol.MAX_BATCH_STATUS) {
            throw new IllegalArgumentException("at most " + GuildProtocol.MAX_BATCH_STATUS + " quests per batch");
        }
    }
}
