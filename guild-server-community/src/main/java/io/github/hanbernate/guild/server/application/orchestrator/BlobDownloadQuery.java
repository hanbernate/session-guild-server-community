package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** Query for one attachment belonging to a commission. */
public record BlobDownloadQuery(String commissionId, String digest) {

    public BlobDownloadQuery {
        commissionId = GuildIds.requireCommissionId(commissionId);
        digest = GuildIds.requireDigest(digest);
    }
}
