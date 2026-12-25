package io.github.hanbernate.guild.server.application.orchestrator;

/** Query for one attachment belonging to a commission. */
public record BlobDownloadQuery(String commissionId, String digest) {
}
