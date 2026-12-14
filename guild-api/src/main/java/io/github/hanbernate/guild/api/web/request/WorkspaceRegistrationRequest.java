package io.github.hanbernate.guild.api.web.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Request of {@code POST /workspaces}: replace the caller's exposed workspace
 * snapshot.
 *
 * <p>The list is authoritative for that node: a workspace missing from it is
 * removed from discovery. Sending an empty list is valid and means "this node
 * currently exposes nothing".</p>
 */
@Schema(description = "Replace the workspaces a node exposes")
public class WorkspaceRegistrationRequest {

    /** Upper bound for one node's exposed set; keeps discovery responses bounded. */
    public static final int MAX_WORKSPACES = 500;

    @Schema(description = "Exposed workspaces; the full replacement set")
    private List<WorkspaceDescriptor> workspaces = new ArrayList<>();

    public WorkspaceRegistrationRequest() {
    }

    public WorkspaceRegistrationRequest(List<WorkspaceDescriptor> workspaces) {
        setWorkspaces(workspaces);
    }

    public List<WorkspaceDescriptor> getWorkspaces() {
        return workspaces;
    }

    public void setWorkspaces(List<WorkspaceDescriptor> workspaces) {
        if (workspaces == null) {
            this.workspaces = new ArrayList<>();
            return;
        }
        if (workspaces.size() > MAX_WORKSPACES) {
            throw new IllegalArgumentException(
                    "at most " + MAX_WORKSPACES + " workspaces may be registered: " + workspaces.size());
        }
        Set<String> seen = new HashSet<>();
        List<WorkspaceDescriptor> copy = new ArrayList<>(workspaces.size());
        for (WorkspaceDescriptor workspace : workspaces) {
            if (workspace == null) {
                throw new IllegalArgumentException("workspaces must not contain null entries");
            }
            if (!seen.add(workspace.getId())) {
                throw new IllegalArgumentException("duplicate workspace id: " + workspace.getId());
            }
            copy.add(workspace);
        }
        this.workspaces = copy;
    }
}
