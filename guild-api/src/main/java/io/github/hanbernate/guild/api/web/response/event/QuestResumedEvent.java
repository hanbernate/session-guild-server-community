package io.github.hanbernate.guild.api.web.response.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code quest.resumed}: wake or restore the contractor session.
 *
 * <p>Carries only the quest id; the receiver resolves the session itself.</p>
 */
@Schema(description = "SSE quest.resumed frame")
public class QuestResumedEvent implements GuildEvent {

    @Schema(description = "Event type", example = "quest.resumed")
    private String type = GuildEventType.QUEST_RESUMED.wireValue();

    @Schema(description = "Quest id")
    private String questId;

    public QuestResumedEvent() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (!GuildEventType.QUEST_RESUMED.wireValue().equals(type)) {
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

    @Override
    public String eventName() {
        return GuildEventType.QUEST_RESUMED.wireValue();
    }
}
