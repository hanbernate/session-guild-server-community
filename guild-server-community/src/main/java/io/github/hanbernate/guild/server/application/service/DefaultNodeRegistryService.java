package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.auth.GuildSignatures;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceView;
import io.github.hanbernate.guild.server.application.security.NodeIdentity;
import io.github.hanbernate.guild.server.application.security.NodeRegistry;
import io.github.hanbernate.guild.server.domain.model.NewNode;
import io.github.hanbernate.guild.server.domain.model.NodeFlagsUpdate;
import io.github.hanbernate.guild.server.domain.model.NodeKeyRotation;
import io.github.hanbernate.guild.server.domain.model.NodeRecord;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.springframework.stereotype.Service;

import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure registry validation and shared node-view mapping.
 *
 * <p>Public-key parsing, duplicate checks and view assembly are implementation
 * behavior behind the {@link NodeRegistryService} boundary.</p>
 */
@Service
public class DefaultNodeRegistryService implements NodeRegistryService {

    @Override
    public NewNode validateRegistration(RegisterNodeCommand command, NodeRegistry registry) {
        if (command == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "register node command is required");
        }
        String nodeId = ValidationUtils.requireNodeId(command.nodeId());
        if (registry.find(nodeId).isPresent()) {
            throw new GuildException(GuildErrorCode.CONFLICT,
                    "node " + nodeId + " is already registered");
        }
        ParsedKey key = parse(command.publicKey());
        ensureFingerprintFree(registry, key.fingerprint(), nodeId);
        return new NewNode(nodeId, key.encoded(), key.fingerprint());
    }

    @Override
    public NodeKeyRotation validateKeyRotation(
            RotateNodePublicKeyCommand command, NodeRegistry registry) {
        if (command == null) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "rotate public key command is required");
        }
        String nodeId = ValidationUtils.requireNodeId(command.nodeId());
        Optional<NodeIdentity> existing = registry.find(nodeId);
        if (existing.isEmpty()) {
            throw new GuildException(GuildErrorCode.NOT_FOUND,
                    "node " + nodeId + " is not registered");
        }
        ParsedKey key = parse(command.publicKey());
        ensureFingerprintFree(registry, key.fingerprint(), nodeId);
        return new NodeKeyRotation(nodeId, key.encoded(), key.fingerprint());
    }

    @Override
    public NodeFlagsUpdate validateUpdate(UpdateNodeCommand command) {
        if (command == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "update node command is required");
        }
        return new NodeFlagsUpdate(
                ValidationUtils.requireNodeId(command.nodeId()),
                command.enabled(), command.origin(), command.worker());
    }

    @Override
    public NodeView toNodeView(NodeRecord record, List<NodeWorkspace> workspaces) {
        NodeView view = new NodeView();
        view.setId(record.id());
        view.setName(record.name());
        view.setDescription(record.description());
        view.setGroups(record.groups());
        List<WorkspaceView> workspaceViews = new ArrayList<>();
        if (workspaces != null) {
            for (NodeWorkspace workspace : workspaces) {
                workspaceViews.add(new WorkspaceView(
                        workspace.workspaceId(),
                        workspace.title(),
                        workspace.description(),
                        workspace.descriptionUpdatedAt() == null
                                ? null : workspace.descriptionUpdatedAt().toString()));
            }
        }
        view.setWorkspaces(workspaceViews);
        view.setEnabled(record.enabled());
        view.setOrigin(record.origin());
        view.setWorker(record.worker());
        view.setAvailable(NodeAvailability.available(record.enabled(), record.worker()));
        view.setReported(NodeAvailability.reported(record.profileUpdatedAt()));
        view.setPublicKeyFingerprint(record.fingerprint());
        view.setProfileUpdatedAt(record.profileUpdatedAt() == null
                ? null : record.profileUpdatedAt().toString());
        return view;
    }

    @Override
    public List<NodeView> toNodeViews(
            List<NodeRecord> records,
            Map<String, List<NodeWorkspace>> workspacesByNode
    ) {
        List<NodeView> views = new ArrayList<>();
        if (records == null) {
            return views;
        }
        for (NodeRecord record : records) {
            views.add(toNodeView(record,
                    workspacesByNode == null ? List.of()
                            : workspacesByNode.getOrDefault(record.id(), List.of())));
        }
        return views;
    }

    @Override
    public NodeIdentity toIdentity(NodeRecord record) {
        PublicKey publicKey = GuildSignatures.parsePublicKey(record.publicKey());
        return new NodeIdentity(
                record.id(),
                record.name(),
                record.description(),
                publicKey,
                record.fingerprint(),
                GuildSignatures.authSource(publicKey),
                record.origin(),
                record.worker(),
                record.enabled(),
                record.groups(),
                record.profileUpdatedAt());
    }

    private static ParsedKey parse(String encoded) {
        PublicKey key = GuildSignatures.parsePublicKey(encoded);
        return new ParsedKey(GuildSignatures.encodePublicKey(key), GuildSignatures.fingerprint(key));
    }

    private static void ensureFingerprintFree(
            NodeRegistry registry, String fingerprint, String nodeId) {
        Optional<NodeIdentity> owner = registry.findByFingerprint(fingerprint);
        if (owner.isPresent() && !nodeId.equals(owner.get().id())) {
            throw new GuildException(GuildErrorCode.CONFLICT,
                    "public key fingerprint is already registered to node " + owner.get().id());
        }
    }

    private record ParsedKey(String encoded, String fingerprint) {
    }
}
