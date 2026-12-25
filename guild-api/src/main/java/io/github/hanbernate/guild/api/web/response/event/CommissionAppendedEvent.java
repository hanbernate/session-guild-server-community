package io.github.hanbernate.guild.api.web.response.event;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code commission.appended}: a follow-up was delivered, or the next round opened.
 *
 * <p>Carries no session id: the receiver resolves the agent session from
 * {@code commissionId} in its own ledger.</p>
 */
@Schema(description = "SSE commission.appended frame")
@Getter
@Setter
public class CommissionAppendedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "commission.appended")
    private String type = GuildEventType.COMMISSION_APPENDED.wireValue();

    @Schema(description = "Commission id")
    private String commissionId;

    @Schema(description = "Follow-up message")
    private String message;

    @Schema(description = "Round being opened or steered", example = "2")
    private Integer round;

    @Schema(description = "Attachments staged for this round")
    private List<FileDescriptor> files = new ArrayList<>();

    public CommissionAppendedEvent() {
    }

    @Override
    public String eventName() {
        return GuildEventType.COMMISSION_APPENDED.wireValue();
    }
}
