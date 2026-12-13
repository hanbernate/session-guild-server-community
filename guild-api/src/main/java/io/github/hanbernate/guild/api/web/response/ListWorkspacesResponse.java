package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code GET /workspaces}.
 */
@Schema(description = "Workspaces visible to the caller")
public class ListWorkspacesResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Responding node")
    private NodeRef node;

    @Schema(description = "Workspaces")
    private List<Workspace> workspaces = new ArrayList<>();

    public ListWorkspacesResponse() {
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

    public NodeRef getNode() {
        return node;
    }

    public void setNode(NodeRef node) {
        if (node == null) {
            throw new IllegalArgumentException("node must not be null");
        }
        this.node = node;
    }

    public List<Workspace> getWorkspaces() {
        return workspaces;
    }

    public void setWorkspaces(List<Workspace> workspaces) {
        this.workspaces = workspaces == null ? new ArrayList<>() : new ArrayList<>(workspaces);
    }
}
