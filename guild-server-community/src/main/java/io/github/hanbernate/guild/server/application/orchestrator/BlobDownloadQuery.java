package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;

/** Query for one attachment belonging to a quest. */
public record BlobDownloadQuery(String questId, String digest) {

    public BlobDownloadQuery {
        questId = GuildIds.requireQuestId(questId);
        digest = GuildIds.requireDigest(digest);
    }
}
