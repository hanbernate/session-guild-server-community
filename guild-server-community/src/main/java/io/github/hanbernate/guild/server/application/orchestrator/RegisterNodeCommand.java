package io.github.hanbernate.guild.server.application.orchestrator;

/** Operator command to register a new trusted node public key. */
public record RegisterNodeCommand(String nodeId, String publicKey) {
}
