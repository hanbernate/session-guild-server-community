package io.github.hanbernate.guild.api.web.response.event;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.response.CommissionRound;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code commission.reported} frame relayed to the initiating node.
 *
 * <p>The payload carries the current round snapshot: its acceptance state,
 * current question and latest report.</p>
 */
@Schema(description = "SSE commission.reported frame")
@Getter
@Setter
public class CommissionReportedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "commission.reported",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String type = GuildEventType.COMMISSION_REPORTED.wireValue();

    @Schema(description = "Commission id", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "q-1a2b3c4d")
    private String commissionId;

    @Schema(description = "Current round snapshot including the latest report",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private CommissionRound currentRound;

    public CommissionReportedEvent() {
    }

    @Override
    public String eventName() {
        return type;
    }
}
