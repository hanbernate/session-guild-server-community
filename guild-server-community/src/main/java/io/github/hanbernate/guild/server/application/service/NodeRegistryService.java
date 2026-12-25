package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.guild.server.application.security.NodeIdentity;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.domain.model.NewNode;
import io.github.hanbernate.guild.server.domain.model.NodeFlagsUpdate;
import io.github.hanbernate.guild.server.domain.model.NodeKeyRotation;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;

import java.util.List;
import java.util.Map;

/**
 * Pure node-registry validation and shared node-view mapping. Public-key
 * parsing, duplicate checks and view assembly are implementation behavior
 * supplied by the racing lanes; this interface fixes the service boundary.
 * Admin and plugin queries use the same {@code NodeView}/{@code WorkspaceView}
 * shape; only their BOMs differ.
 */
public interface NodeRegistryService {

    NewNode validateRegistration(RegisterNodeCommand command, NodeRegistry registry);

    NodeKeyRotation validateKeyRotation(RotateNodePublicKeyCommand command, NodeRegistry registry);

    NodeFlagsUpdate validateUpdate(UpdateNodeCommand command);

    NodeView toNodeView(NodeRecord record, List<NodeWorkspace> workspaces);

    List<NodeView> toNodeViews(
            List<NodeRecord> records,
            Map<String, List<NodeWorkspace>> workspacesByNode
    );

    NodeIdentity toIdentity(NodeRecord record);
}
