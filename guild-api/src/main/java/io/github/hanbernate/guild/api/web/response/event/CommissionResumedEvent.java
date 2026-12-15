package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code commission.resumed}: wake or restore the agent session.
 *
 * <p>Carries only the commission id; the receiver resolves the session itself.</p>
 */
@Schema(description = "SSE commission.resumed frame")
public class CommissionResumedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "commission.resumed")
    private String type = GuildEventType.COMMISSION_RESUMED.wireValue();

    @Schema(description = "Commission id")
    private String commissionId;

    public CommissionResumedEvent() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (!GuildEventType.COMMISSION_RESUMED.wireValue().equals(type)) {
            throw new IllegalArgumentException("unexpected event type: " + type);
        }
        this.type = type;
    }

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = GuildIds.requireCommissionId(commissionId);
    }

    @Override
    public String eventName() {
        return GuildEventType.COMMISSION_RESUMED.wireValue();
    }
}
