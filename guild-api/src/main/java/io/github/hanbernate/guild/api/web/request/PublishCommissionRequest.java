package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.web.FileDescriptor;
import io.github.hanbernate.guild.api.web.CommissionAccess;
import io.github.hanbernate.guild.api.web.RoutingInfo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /commissions}.
 */
@Schema(description = "Publish one commission to a workspace on a worker node")
public class PublishCommissionRequest {

    @Schema(description = "Target worker node id",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "winbox")
    private String node;

    @Schema(description = "Workspace id inside the target node; not the routing key",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    private String workspace;

    @Schema(description = "Display title", example = "Re-render the third shot")
    private String title;

    @Schema(description = "Requirement text", maxLength = 1048576,
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String commission;

    @Schema(description = "Delegation value (委托价值); optional non-negative integer, defaults to 0",
            defaultValue = "0", minimum = "0", example = "1000")
    private Long commissionValue = 0L;

    @Schema(description = "Receiving group id; omit to use the owner's primary group")
    private String group;

    @Schema(description = "Commission ACL (owner/group/other x read/write/complete); default 750")
    private CommissionAccess access = CommissionAccess.default750();

    @Schema(description = "Sandbox preset hint; the target node decides the execution grant")
    private String sandboxPermission;

    @Schema(description = "Original delegator information")
    private Client client;

    @Schema(description = "Why and how the target was selected; required for remote publish",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private RoutingInfo routing;

    @Schema(description = "Files already uploaded to the target peer")
    private List<FileDescriptor> files = new ArrayList<>();

    public PublishCommissionRequest() {
    }

    public String getNode() {
        return node;
    }

    public void setNode(String node) {
        this.node = GuildIds.requireNodeId(node);
    }

    public String getWorkspace() {
        return workspace;
    }

    public void setWorkspace(String workspace) {
        this.workspace = GuildIds.requireWorkspaceRemoteId(workspace);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
    }

    public String getCommission() {
        return commission;
    }

    public void setCommission(String commission) {
        this.commission = GuildIds.requireNonBlank(commission, "commission");
    }

    public Long getCommissionValue() {
        return commissionValue;
    }

    public void setCommissionValue(Long commissionValue) {
        if (commissionValue == null) {
            this.commissionValue = 0L;
            return;
        }
        if (commissionValue < 0) {
            throw new IllegalArgumentException("commissionValue must be >= 0: " + commissionValue);
        }
        this.commissionValue = commissionValue;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        String normalized = GuildIds.blankToNull(group);
        this.group = normalized == null ? null : GuildIds.requireGroupId(normalized);
    }

    public CommissionAccess getAccess() {
        return access;
    }

    public void setAccess(CommissionAccess access) {
        this.access = access == null ? CommissionAccess.default750() : access;
    }

    public String getSandboxPermission() {
        return sandboxPermission;
    }

    public void setSandboxPermission(String sandboxPermission) {
        this.sandboxPermission = GuildIds.blankToNull(sandboxPermission);
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public RoutingInfo getRouting() {
        return routing;
    }

    public void setRouting(RoutingInfo routing) {
        this.routing = routing;
    }

    public List<FileDescriptor> getFiles() {
        return files;
    }

    public void setFiles(List<FileDescriptor> files) {
        this.files = files == null ? new ArrayList<>() : new ArrayList<>(files);
    }
}
