package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;

/**
 * Pure validation of a signed node report. Implementations check that the
 * body nodeId equals the signed principal and return the normalized snapshot.
 */
public interface NodeReportService {

    NodeSnapshot validate(ReportNodeCommand command, GuildPrincipal caller);
}
