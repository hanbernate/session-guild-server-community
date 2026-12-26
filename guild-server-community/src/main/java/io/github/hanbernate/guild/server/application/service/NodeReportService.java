package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;

import java.time.Instant;

/**
 * Pure validation and report planning. Implementations check that the body
 * nodeId equals the signed principal, normalize the snapshot, and assemble the
 * response plan without performing IO.
 */
public interface NodeReportService {

    NodeSnapshot validate(ReportNodeCommand command, GuildPrincipal caller);

    NodeReportPlan plan(ReportNodeCommand command, GuildPrincipal caller, Instant now);
}
