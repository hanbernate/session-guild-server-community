package io.github.hanbernate.guild.server.application.orchestrator;

/** Command to store one uploaded file; the bytes arrive as a separate stream. */
public record BlobUploadCommand(String fileName) {
}
