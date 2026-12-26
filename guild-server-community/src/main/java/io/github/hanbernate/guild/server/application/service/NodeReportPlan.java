package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;

/** Pure result of planning one accepted node-profile report. */
public record NodeReportPlan(NodeSnapshot snapshot, NodeReportResult result) {
}
