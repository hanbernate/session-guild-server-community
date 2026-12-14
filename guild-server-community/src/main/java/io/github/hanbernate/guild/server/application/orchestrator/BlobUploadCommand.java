package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** Command to store one uploaded file; the bytes arrive as a separate stream. */
public record BlobUploadCommand(String fileName) {

    public BlobUploadCommand {
        fileName = GuildIds.requireNonBlank(fileName, "fileName");
    }
}
