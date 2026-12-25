package io.github.hanbernate.guild.api.web.response.event;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code commission.resumed}: wake or restore the agent session.
 *
 * <p>Carries only the commission id; the receiver resolves the session itself.</p>
 */
@Schema(description = "SSE commission.resumed frame")
@Getter
@Setter
public class CommissionResumedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "commission.resumed")
    private String type = GuildEventType.COMMISSION_RESUMED.wireValue();

    @Schema(description = "Commission id")
    private String commissionId;

    public CommissionResumedEvent() {
    }

    @Override
    public String eventName() {
        return GuildEventType.COMMISSION_RESUMED.wireValue();
    }
}
