package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.GuildProtocol;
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
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract of the pure node-registry service shared by the admin console and
 * the plugin routes: public-key parsing with SPKI fingerprints, duplicate and
 * unknown-node failures mapped to 409/404, partial flag updates, and the
 * shared {@code NodeView}/{@code WorkspaceView} projection that only the BOM
 * differs between admin and plugin queries.
 */
class NodeRegistryServiceContractTest {

    private static NodeRegistryService service() {
        return ServiceImplementations.require(NodeRegistryService.class);
    }

    // ---------------------------------------------------------- registration

    @Test
    void registeringANewNodeParsesTheKeyAndComputesTheSpkiFingerprint() throws Exception {
        KeyPair pair = ed25519();
        String publicKey = GuildSignatures.encodePublicKey(pair.getPublic());

        NewNode node = service().validateRegistration(
                new RegisterNodeCommand("winbox", publicKey), registry());

        assertEquals("winbox", node.id());
        assertEquals(publicKey, node.publicKey());
        assertEquals(GuildSignatures.fingerprint(pair.getPublic()), node.fingerprint());
    }

    @Test
    void registeringAKnownNodeIsAConflict() throws Exception {
        NodeRegistryService service = service();
        KeyPair pair = ed25519();
        RegisterNodeCommand command = new RegisterNodeCommand(
                "winbox", GuildSignatures.encodePublicKey(pair.getPublic()));

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validateRegistration(command, registry(identity("winbox"))));

        assertEquals(GuildErrorCode.CONFLICT, failure.code());
        assertEquals(409, failure.code().httpStatus());
    }

    @Test
    void registrationRejectsMalformedIdsAndKeys() {
        NodeRegistryService service = service();
        NodeRegistry empty = registry();

        GuildException badId = assertThrows(GuildException.class,
                () -> service.validateRegistration(
                        new RegisterNodeCommand("bad node", "any-key"), empty));
        assertEquals(GuildErrorCode.REQUEST, badId.code());

        GuildException blankKey = assertThrows(GuildException.class,
                () -> service.validateRegistration(
                        new RegisterNodeCommand("winbox", "  "), empty));
        assertEquals(GuildErrorCode.REQUEST, blankKey.code());

        GuildException notAKey = assertThrows(GuildException.class,
                () -> service.validateRegistration(
                        new RegisterNodeCommand("winbox", "not-a-public-key"), empty));
        assertEquals(GuildErrorCode.REQUEST, notAKey.code());
    }

    // ------------------------------------------------------------- rotation

    @Test
    void rotatingAnUnknownNodeIsNotFound() throws Exception {
        NodeRegistryService service = service();
        KeyPair pair = ed25519();

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validateKeyRotation(
                        new RotateNodePublicKeyCommand("ghost",
                                GuildSignatures.encodePublicKey(pair.getPublic())),
                        registry()));

        assertEquals(GuildErrorCode.NOT_FOUND, failure.code());
        assertEquals(404, failure.code().httpStatus());
    }

    @Test
    void rotatingAKnownNodeRecomputesTheFingerprint() throws Exception {
        KeyPair pair = ed25519();
        String publicKey = GuildSignatures.encodePublicKey(pair.getPublic());

        NodeKeyRotation rotation = service().validateKeyRotation(
                new RotateNodePublicKeyCommand("winbox", publicKey),
                registry(identity("winbox")));

        assertEquals("winbox", rotation.nodeId());
        assertEquals(publicKey, rotation.publicKey());
        assertEquals(GuildSignatures.fingerprint(pair.getPublic()), rotation.fingerprint());
    }

    @Test
    void rotationRejectsABlankKey() {
        NodeRegistryService service = service();
        GuildException failure = assertThrows(GuildException.class,
                () -> service.validateKeyRotation(
                        new RotateNodePublicKeyCommand("winbox", " "), registry(identity("winbox"))));

        assertEquals(GuildErrorCode.REQUEST, failure.code());
    }

    // ---------------------------------------------------------- flag update

    @Test
    void aPartialUpdateKeepsTheUnspecifiedFlags() {
        NodeFlagsUpdate update = service().validateUpdate(
                new UpdateNodeCommand("winbox", true, null, null));

        assertEquals("winbox", update.nodeId());
        assertEquals(Boolean.TRUE, update.enabled());
        assertNull(update.origin(), "unspecified flags stay null so the store keeps them");
        assertNull(update.worker());
    }

    @Test
    void anUpdateWithoutAnyFlagIsRejectedByTheCommand() {
        GuildException failure = assertThrows(GuildException.class,
                () -> new UpdateNodeCommand("winbox", null, null, null));

        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertEquals(400, failure.code().httpStatus());
    }

    // --------------------------------------------------- fingerprint conflicts

    @Test
    void registeringAKeyThatAnotherNodeAlreadyUsesIsAConflict() throws Exception {
        NodeRegistryService service = service();
        KeyPair shared = ed25519();
        NodeRegistry registry = registry(identityUsing("other-node", shared));

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validateRegistration(
                        new RegisterNodeCommand("winbox",
                                GuildSignatures.encodePublicKey(shared.getPublic())),
                        registry));

        assertEquals(GuildErrorCode.CONFLICT, failure.code());
        assertEquals(409, failure.code().httpStatus());
    }

    @Test
    void rotatingOntoAKeyThatAnotherNodeAlreadyUsesIsAConflict() throws Exception {
        NodeRegistryService service = service();
        KeyPair shared = ed25519();
        NodeRegistry registry = registry(identity("winbox"), identityUsing("other-node", shared));

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validateKeyRotation(
                        new RotateNodePublicKeyCommand("winbox",
                                GuildSignatures.encodePublicKey(shared.getPublic())),
                        registry));

        assertEquals(GuildErrorCode.CONFLICT, failure.code());
        assertEquals(409, failure.code().httpStatus());
    }

    @Test
    void rotatingANodeToItsOwnCurrentKeyIsAllowed() throws Exception {
        NodeRegistryService service = service();
        KeyPair own = ed25519();
        NodeRegistry registry = registry(identityUsing("winbox", own));

        NodeKeyRotation rotation = service.validateKeyRotation(
                new RotateNodePublicKeyCommand("winbox",
                        GuildSignatures.encodePublicKey(own.getPublic())),
                registry);

        assertEquals("winbox", rotation.nodeId());
        assertEquals(GuildSignatures.fingerprint(own.getPublic()), rotation.fingerprint());
    }

    // ------------------------------------------------------------ view mapping

    @Test
    void theNodeViewCarriesRegistryMetadataAndNestedWorkspaces() throws Exception {
        KeyPair pair = ed25519();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        Instant profileUpdatedAt = Instant.parse("2026-12-20T00:00:00Z");
        NodeRecord record = record("winbox", pair, profileUpdatedAt);
        NodeWorkspace workspace = new NodeWorkspace(
                "abc", "Render pipeline", "video",
                Instant.parse("2026-12-19T08:00:00Z"));

        NodeView view = service().toNodeView(record, List.of(workspace));

        assertEquals("winbox", view.getId());
        assertEquals("Render box", view.getName());
        assertEquals("a worker", view.getDescription());
        assertEquals(List.of("render-team"), view.getGroups());
        // Admin-only fields live on the shared shape; only the BOM differs.
        assertEquals(Boolean.TRUE, view.getEnabled());
        assertEquals(Boolean.TRUE, view.getOrigin());
        assertEquals(Boolean.FALSE, view.getWorker());
        assertEquals(fingerprint, view.getPublicKeyFingerprint());
        assertEquals(profileUpdatedAt, Instant.parse(view.getProfileUpdatedAt()));

        assertEquals(1, view.getWorkspaces().size());
        WorkspaceView mapped = view.getWorkspaces().get(0);
        assertEquals("abc", mapped.getId());
        assertEquals("Render pipeline", mapped.getTitle());
        assertEquals("video", mapped.getDescription());
        assertEquals(Instant.parse("2026-12-19T08:00:00Z"),
                Instant.parse(mapped.getDescriptionUpdatedAt()));
    }

    @Test
    void availableIsEnabledAndWorker() throws Exception {
        NodeRegistryService service = service();
        Instant now = Instant.parse("2026-12-20T00:00:00Z");

        NodeView usable = service.toNodeView(
                record("winbox", ed25519(), now, true, true, true), List.of());
        assertEquals(Boolean.TRUE, usable.getEnabled());
        assertEquals(Boolean.TRUE, usable.getWorker());
        assertEquals(Boolean.TRUE, usable.getAvailable(),
                "admin available = enabled && worker");

        NodeView readOnly = service.toNodeView(
                record("winbox", ed25519(), now, true, true, false), List.of());
        assertEquals(Boolean.FALSE, readOnly.getAvailable(),
                "a non-worker node is not available for dispatch");

        NodeView disabled = service.toNodeView(
                record("winbox", ed25519(), now, false, true, true), List.of());
        assertEquals(Boolean.FALSE, disabled.getAvailable(),
                "a disabled node is not available");
    }

    @Test
    void recordsNormalizeNullsAndNullTimestampsMapToNull() throws Exception {
        NodeRegistryService service = service();
        KeyPair pair = ed25519();

        NodeRecord record = new NodeRecord(
                "winbox", null, null,
                GuildSignatures.encodePublicKey(pair.getPublic()),
                GuildSignatures.fingerprint(pair.getPublic()),
                true, true, false, null, null);
        assertEquals("winbox", record.name(), "a missing display name falls back to the id");
        assertEquals("", record.description());
        assertTrue(record.groups().isEmpty());
        assertNull(record.profileUpdatedAt());

        NodeView view = service.toNodeView(record,
                List.of(new NodeWorkspace("abc", null, null, null)));
        assertEquals("winbox", view.getName());
        assertEquals("", view.getDescription());
        assertTrue(view.getGroups().isEmpty());
        assertNull(view.getProfileUpdatedAt(), "a null profile timestamp stays null");
        WorkspaceView workspace = view.getWorkspaces().get(0);
        assertEquals("", workspace.getTitle(), "null workspace title becomes empty");
        assertEquals("", workspace.getDescription());
        assertNull(workspace.getDescriptionUpdatedAt(), "a null workspace timestamp stays null");

        NodeIdentity identity = service.toIdentity(record);
        assertEquals("winbox", identity.name());
        assertEquals("", identity.description());
        assertTrue(identity.groups().isEmpty());
        assertNull(identity.profileUpdatedAt());
    }

    @Test
    void nodeViewsGroupWorkspacesByParentNode() throws Exception {
        NodeRecord winbox = record("winbox", ed25519(), Instant.parse("2026-12-20T00:00:00Z"));
        NodeRecord other = record("other", ed25519(), Instant.parse("2026-12-20T00:00:00Z"));
        Map<String, List<NodeWorkspace>> workspaces = new HashMap<>();
        workspaces.put("winbox", List.of(
                new NodeWorkspace("abc", "Render pipeline", "", null)));
        workspaces.put("other", List.of());

        List<NodeView> views = service().toNodeViews(List.of(winbox, other), workspaces);

        assertEquals(2, views.size());
        assertEquals(1, views.get(0).getWorkspaces().size());
        assertEquals("abc", views.get(0).getWorkspaces().get(0).getId());
        assertTrue(views.get(1).getWorkspaces().isEmpty());
    }

    @Test
    void toIdentityParsesTheRegisteredKeyAndAuthSource() throws Exception {
        // One key per record: publicKey and fingerprint must describe the same key.
        KeyPair pair = ed25519();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        NodeRecord record = record("winbox", pair, Instant.parse("2026-12-20T00:00:00Z"));

        NodeIdentity identity = service().toIdentity(record);

        assertEquals("winbox", identity.id());
        assertEquals("Render box", identity.name());
        assertArrayEquals(pair.getPublic().getEncoded(), identity.publicKey().getEncoded());
        assertEquals(fingerprint, identity.fingerprint());
        assertEquals(GuildSignatures.fingerprint(identity.publicKey()), identity.fingerprint());
        assertEquals(GuildProtocol.AUTH_ED25519, identity.authSource());
        assertTrue(identity.enabled());
        assertTrue(identity.origin());
        assertFalse(identity.worker());
        assertEquals(List.of("render-team"), identity.groups());
    }

    // -------------------------------------------------------------- helpers

    private static NodeRecord record(String id, KeyPair key, Instant profileUpdatedAt) {
        return record(id, key, profileUpdatedAt, true, true, false);
    }

    private static NodeRecord record(
            String id, KeyPair key, Instant profileUpdatedAt,
            boolean enabled, boolean origin, boolean worker) {
        return new NodeRecord(
                id, "Render box", "a worker",
                GuildSignatures.encodePublicKey(key.getPublic()),
                GuildSignatures.fingerprint(key.getPublic()),
                enabled, origin, worker,
                List.of("render-team"), profileUpdatedAt);
    }

    private static NodeIdentity identityUsing(String id, KeyPair pair) {
        return new NodeIdentity(
                id, id, "",
                pair.getPublic(),
                GuildSignatures.fingerprint(pair.getPublic()),
                GuildProtocol.AUTH_ED25519,
                true, true, true,
                List.of(),
                Instant.parse("2026-12-20T00:00:00Z"));
    }

    private static NodeIdentity identity(String id) {
        try {
            KeyPair pair = ed25519();
            return new NodeIdentity(
                    id, id, "",
                    pair.getPublic(),
                    GuildSignatures.fingerprint(pair.getPublic()),
                    GuildProtocol.AUTH_ED25519,
                    true, true, true,
                    List.of(),
                    Instant.parse("2026-12-20T00:00:00Z"));
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static NodeRegistry registry(NodeIdentity... identities) {
        Map<String, NodeIdentity> byId = new HashMap<>();
        Map<String, NodeIdentity> byFingerprint = new HashMap<>();
        for (NodeIdentity identity : identities) {
            byId.put(identity.id(), identity);
            byFingerprint.put(identity.fingerprint(), identity);
        }
        return new NodeRegistry() {
            @Override
            public Optional<NodeIdentity> find(String nodeId) {
                return Optional.ofNullable(byId.get(nodeId));
            }

            @Override
            public Optional<NodeIdentity> findByFingerprint(String fingerprint) {
                return Optional.ofNullable(byFingerprint.get(fingerprint));
            }

            @Override
            public List<NodeIdentity> all() {
                return List.copyOf(byId.values());
            }

            @Override
            public void reload() {
                // immutable test registry
            }
        };
    }

    private static KeyPair ed25519() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception failure) {
            throw new IllegalStateException("Ed25519 is not available", failure);
        }
    }
}
