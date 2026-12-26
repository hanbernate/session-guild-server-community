package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Pure validation and report planning.
 *
 * <p>The signed principal is authoritative; the body may only report the
 * caller's own identity, display profile and complete workspace snapshot.
 * Planning also produces the response result without performing IO.</p>
 */
@Service
public class DefaultNodeReportService implements NodeReportService {

    @Override
    public NodeSnapshot validate(ReportNodeCommand command, GuildPrincipal caller) {
        String nodeId = requireSignedNodeId(command, caller);
        return new NodeSnapshot(nodeId, command.name(), command.description(),
                command.workspaces());
    }

    @Override
    public NodeReportPlan plan(ReportNodeCommand command, GuildPrincipal caller, Instant now) {
        NodeSnapshot snapshot = validate(command, caller);
        NodeReportResult result = new NodeReportResult(
                snapshot.nodeId(), snapshot.workspaces().size(), now);
        return new NodeReportPlan(snapshot, result);
    }

    private static String requireSignedNodeId(
            ReportNodeCommand command, GuildPrincipal caller) {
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
        return nodeId;
    }
}
