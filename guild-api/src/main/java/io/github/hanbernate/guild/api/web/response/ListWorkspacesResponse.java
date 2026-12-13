package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code GET /workspaces}.
 *
 * <p>The response is filtered by the authenticated caller: {@code nodes} only
 * contains nodes the caller may use, and {@code workspaces} only contains
 * workspaces it may operate on. {@code workspaces} remains a flat projection
 * because the existing plugin consumes it; {@code nodes} adds the public keys
 * needed by newer clients.</p>
 */
@Schema(description = "Workspaces visible to the caller")
public class ListWorkspacesResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Nodes trusted by the caller")
    private List<TrustedNode> nodes = new ArrayList<>();

    @Schema(description = "Workspaces the caller may operate on")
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

    public List<TrustedNode> getNodes() {
        return nodes;
    }

    public void setNodes(List<TrustedNode> nodes) {
        this.nodes = nodes == null ? new ArrayList<>() : new ArrayList<>(nodes);
    }

    public List<Workspace> getWorkspaces() {
        return workspaces;
    }

    public void setWorkspaces(List<Workspace> workspaces) {
        this.workspaces = workspaces == null ? new ArrayList<>() : new ArrayList<>(workspaces);
    }
}
