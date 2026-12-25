package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure validation of a signed node profile report.
 *
 * <p>The signed principal is authoritative; the body may only report the
 * caller's own identity, display profile and complete workspace snapshot.</p>
 */
@Service
public class DefaultNodeReportService implements NodeReportService {

    @Override
    public NodeSnapshot validate(ReportNodeCommand command, GuildPrincipal caller) {
        if (caller == null) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "signed caller principal is required");
        }
        if (command == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "node report command is required");
        }
        String nodeId = caller.nodeId();
        if (!nodeId.equals(command.nodeId())) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "nodeId in the body must equal the signed X-Guild-Node identity");
        }
        if (command.workspaces() != null) {
            Set<String> seen = new HashSet<>();
            for (NodeWorkspace workspace : command.workspaces()) {
                if (!seen.add(workspace.workspaceId())) {
                    throw new GuildException(GuildErrorCode.REQUEST,
                            "duplicate workspace id " + workspace.workspaceId());
                }
            }
        }
        return new NodeSnapshot(nodeId, command.name(), command.description(),
                command.workspaces());
    }
}
