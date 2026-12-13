package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.model.QuestMode;
import io.github.hanbernate.guild.api.web.FileDescriptor;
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

    @Schema(description = "Reporting discipline", allowableValues = {"review", "unattended"},
            defaultValue = "review")
    private String mode = QuestMode.REVIEW.wireValue();

    @Schema(description = "Requested preset hint; the target node decides the grant")
    private String permission;

    @Schema(description = "Optional model selection for the contractor session")
    private ModelSelection selection;

    @Schema(description = "Initiating client session")
    private ClientRef client;

    @Schema(description = "Initiating peer")
    private Initiator initiator;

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

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = QuestMode.normalizeOrDefault(mode);
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = GuildIds.blankToNull(permission);
    }

    public ModelSelection getSelection() {
        return selection;
    }

    public void setSelection(ModelSelection selection) {
        if (selection != null) {
            selection.validate();
        }
        this.selection = selection;
    }

    public ClientRef getClient() {
        return client;
    }

    public void setClient(ClientRef client) {
        this.client = client;
    }

    public Initiator getInitiator() {
        return initiator;
    }

    public void setInitiator(Initiator initiator) {
        this.initiator = initiator;
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }

    public QuestMode modeValue() {
        return QuestMode.fromWire(mode);
    }
}
