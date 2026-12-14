package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.QuestAccess;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /quests}.
 */
@Schema(description = "Publish one quest to a workspace on a worker node")
public class PublishQuestRequest {

    @Schema(description = "Protocol version", defaultValue = "1", example = "1")
    private Integer protocol = GuildProtocol.VERSION;

    @Schema(description = "Idempotency key, unique per origin node", example = "q-1a2b3c4d")
    private String questId;

    @Schema(description = "Workspace routing key or unique title",
            example = "winbox/6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    private String workspace;

    @Schema(description = "Display title", example = "Re-render the third shot")
    private String title;

    @Schema(description = "Requirement text", maxLength = 1048576)
    private String quest;

    @Schema(description = "Delegation value (委托价值); optional non-negative integer, defaults to 0",
            defaultValue = "0", minimum = "0", example = "1000")
    private Long questValue = 0L;

    @Schema(description = "Receiving group id; omit to use the owner's primary group")
    private String group;

    @Schema(description = "Quest ACL (owner/group/other x read/write/complete); default 750")
    private QuestAccess access = QuestAccess.default750();

    @Schema(description = "Sandbox preset hint; the target node decides the execution grant")
    private String permission;

    @Schema(description = "Original delegator information")
    private Client client;

    @Schema(description = "Guild server information")
    private GuildInfo guild;

    @Schema(description = "Files already uploaded to the target peer")
    private List<FileDescriptor> files = new ArrayList<>();

    public PublishQuestRequest() {
    }

    public Integer getProtocol() {
        return protocol;
    }

    public void setProtocol(Integer protocol) {
        if (protocol == null) {
            this.protocol = GuildProtocol.VERSION;
            return;
        }
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = GuildIds.requireQuestId(questId);
    }

    public String getWorkspace() {
        return workspace;
    }

    public void setWorkspace(String workspace) {
        this.workspace = GuildIds.requireNonBlank(workspace, "workspace");
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
    }

    public String getQuest() {
        return quest;
    }

    public void setQuest(String quest) {
        this.quest = GuildIds.requireNonBlank(quest, "quest");
    }

    public Long getQuestValue() {
        return questValue;
    }

    public void setQuestValue(Long questValue) {
        if (questValue == null) {
            this.questValue = 0L;
            return;
        }
        if (questValue < 0) {
            throw new IllegalArgumentException("questValue must be >= 0: " + questValue);
        }
        this.questValue = questValue;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        String normalized = GuildIds.blankToNull(group);
        this.group = normalized == null ? null : GuildIds.requireGroupId(normalized);
    }

    public QuestAccess getAccess() {
        return access;
    }

    public void setAccess(QuestAccess access) {
        this.access = access == null ? QuestAccess.default750() : access;
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = GuildIds.blankToNull(permission);
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public GuildInfo getGuild() {
        return guild;
    }

    public void setGuild(GuildInfo guild) {
        this.guild = guild;
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }
}
