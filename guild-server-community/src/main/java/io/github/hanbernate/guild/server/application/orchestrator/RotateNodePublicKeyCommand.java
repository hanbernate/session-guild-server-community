package io.github.hanbernate.guild.server.application.orchestrator;

/** Operator command to rotate an existing node's trusted public key. */
public record RotateNodePublicKeyCommand(String nodeId, String publicKey) {
}
