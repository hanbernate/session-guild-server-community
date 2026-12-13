package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.QuestAccess;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /quests}.
 */
@Schema(description = "Quest accepted by the target node")
public class PublishQuestResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Quest id")
    private String questId;

    @Schema(description = "Contractor session id on the target node")
    private String sessionId;

    @Schema(description = "Contractor session title")
    private String title;

    @Schema(description = "Target workspace")
    private WorkspaceRef workspace;

    @Schema(description = "Receiving group")
    private String group;

    @Schema(description = "Effective quest ACL")
    private QuestAccess access;

    @Schema(description = "Preset actually granted by the target")
    private String permission;

    @Schema(description = "Files staged into the contractor session")
    private List<FileDescriptor> files = new ArrayList<>();

    @Schema(description = "Whether this is an idempotent replay")
    private Boolean duplicate;

    @Schema(description = "Human-readable notes")
    private List<String> notes = new ArrayList<>();

    @Schema(description = "Hub relay metadata")
    private RelayInfo relay;

    public PublishQuestResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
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

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = GuildIds.requireNonBlank(sessionId, "sessionId");
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
    }

    public WorkspaceRef getWorkspace() {
        return workspace;
    }

    public void setWorkspace(WorkspaceRef workspace) {
        if (workspace == null) {
            throw new IllegalArgumentException("workspace must not be null");
        }
        this.workspace = workspace;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public QuestAccess getAccess() {
        return access;
    }

    public void setAccess(QuestAccess access) {
        this.access = access;
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = GuildIds.blankToNull(permission);
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }

    public Boolean getDuplicate() {
        return duplicate;
    }

    public void setDuplicate(Boolean duplicate) {
        this.duplicate = duplicate;
    }

    public List<String> getNotes() {
        return notes;
    }

    public void setNotes(List<String> notes) {
        this.notes = notes == null ? new ArrayList<>() : new ArrayList<>(notes);
    }

    public RelayInfo getRelay() {
        return relay;
    }

    public void setRelay(RelayInfo relay) {
        this.relay = relay;
    }
}
