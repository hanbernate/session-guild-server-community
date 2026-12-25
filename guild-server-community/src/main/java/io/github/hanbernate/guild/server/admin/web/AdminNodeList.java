package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.server.application.orchestrator.NodeView;

import java.util.List;

/** BOM-selected {@code data} payload of {@code POST /api/web/nodes/query}. */
public record AdminNodeList(List<NodeView> nodes) {
}
