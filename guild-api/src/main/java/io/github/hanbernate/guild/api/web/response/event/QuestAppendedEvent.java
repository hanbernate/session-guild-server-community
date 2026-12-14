package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code quest.appended}: a follow-up was delivered, or the next round opened.
 *
 * <p>Carries no session id: the receiver resolves the contractor session from
 * {@code questId} in its own ledger.</p>
 */
@Schema(description = "SSE quest.appended frame")
public class QuestAppendedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "quest.appended")
    private String type = GuildEventType.QUEST_APPENDED.wireValue();

    @Schema(description = "Quest id")
    private String questId;

    @Schema(description = "Follow-up message")
    private String message;

    @Schema(description = "Round being opened or steered", example = "2")
    private Integer round;

    @Schema(description = "Attachments staged for this round")
    private List<FileDescriptor> files = new ArrayList<>();

    public QuestAppendedEvent() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (!GuildEventType.QUEST_APPENDED.wireValue().equals(type)) {
            throw new IllegalArgumentException("unexpected event type: " + type);
        }
        this.type = type;
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = GuildIds.requireQuestId(questId);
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
        return GuildEventType.QUEST_APPENDED.wireValue();
    }
}
