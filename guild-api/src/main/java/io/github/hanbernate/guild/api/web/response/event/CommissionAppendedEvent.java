package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.GuildIds;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (!GuildEventType.COMMISSION_APPENDED.wireValue().equals(type)) {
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

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = GuildIds.requireNonBlank(message, "message");
    }

    public Integer getRound() {
        return round;
    }

    public void setRound(Integer round) {
        if (round != null && round < 1) {
            throw new IllegalArgumentException("round must be positive");
        }
        this.round = round;
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }

    @Override
    public String eventName() {
        return GuildEventType.COMMISSION_APPENDED.wireValue();
    }
}
