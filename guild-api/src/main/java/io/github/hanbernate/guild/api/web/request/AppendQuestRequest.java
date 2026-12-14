package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /quests/{questId}/append}.
 *
 * <p>The request carries no session id: the receiver looks the contractor
 * session up from {@code questId} in its own ledger. A caller that guessed a
 * session cannot steer someone else's quest.</p>
 */
@Schema(description = "Append a follow-up or open the next round")
public class AppendQuestRequest {

    @Schema(description = "Quest id; the path parameter is authoritative")
    private String questId;

    @Schema(description = "Follow-up message")
    private String message;

    @Schema(description = "Round being opened or steered", example = "2")
    private Integer round;

    @Schema(description = "Files already uploaded to the target")
    private List<FileDescriptor> files = new ArrayList<>();

    public AppendQuestRequest() {
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId == null || questId.isBlank() ? null : GuildIds.requireQuestId(questId);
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
}
